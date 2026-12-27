"""Kafka worker for claim.scoring.requested -> claim.scoring.completed with idempotency."""

from __future__ import annotations

import json
import logging
import os
import threading
import time
from collections import OrderedDict
from typing import Any

from app.model import ClaimRiskModel
from app.policy_rag import PolicyVectorStore
from app.scoring_service import score_and_explain, unavailable_ml_response

logger = logging.getLogger(__name__)


class IdempotencyCache:
    """Bounded in-memory idempotency cache for processed Kafka event IDs."""

    def __init__(self, max_size: int = 5000) -> None:
        self._max_size = max_size
        self._seen: OrderedDict[str, None] = OrderedDict()

    def seen_or_mark(self, event_id: str) -> bool:
        if event_id in self._seen:
            return True
        self._seen[event_id] = None
        if len(self._seen) > self._max_size:
            self._seen.popitem(last=False)
        return False


def process_scoring_request_event(
    event: dict[str, Any],
    model: ClaimRiskModel,
    store: PolicyVectorStore,
    idempotency_cache: IdempotencyCache,
) -> dict[str, Any] | None:
    """Process a single claim.scoring.requested event; returns completed event dict or None if duplicate."""
    event_id = event.get("eventId")
    claim_id = event.get("claimId")
    check_history_id = event.get("checkHistoryId")
    payload = event.get("payload") or {}

    if not event_id or claim_id is None:
        logger.warning("Ignoring malformed scoring request without eventId/claimId: %s", event)
        return None

    if idempotency_cache.seen_or_mark(str(event_id)):
        logger.info("Duplicate claim.scoring.requested ignored: eventId=%s", event_id)
        return None

    try:
        ml_analysis = score_and_explain(payload, model, store)
    except Exception as exc:
        logger.exception("Error scoring claimId=%s, eventId=%s: %s", claim_id, event_id, exc)
        ml_analysis = unavailable_ml_response(f"ML scoring error: {exc}")

    return {
        "eventId": event_id,
        "claimId": claim_id,
        "checkHistoryId": check_history_id,
        "mlAnalysis": ml_analysis,
    }


class KafkaScoringWorker:
    """Background daemon thread consuming claim.scoring.requested and publishing claim.scoring.completed."""

    def __init__(self, model: ClaimRiskModel, store: PolicyVectorStore) -> None:
        self.model = model
        self.store = store
        self.bootstrap_servers = os.getenv("KAFKA_BOOTSTRAP_SERVERS", "localhost:9092")
        self.requested_topic = os.getenv("KAFKA_REQUESTED_TOPIC", "claim.scoring.requested")
        self.completed_topic = os.getenv("KAFKA_COMPLETED_TOPIC", "claim.scoring.completed")
        self.group_id = os.getenv("KAFKA_CONSUMER_GROUP", "claim-denial-ml-service")
        self.enabled = os.getenv("KAFKA_ENABLED", "true").lower() == "true"
        self.idempotency_cache = IdempotencyCache()
        self._stop_event = threading.Event()
        self._thread: threading.Thread | None = None

    def start(self) -> None:
        if not self.enabled:
            logger.info("KafkaScoringWorker disabled (KAFKA_ENABLED=false).")
            return
        if self._thread is not None and self._thread.is_alive():
            return
        self._stop_event.clear()
        self._thread = threading.Thread(target=self._run_loop, name="kafka-scoring-worker", daemon=True)
        self._thread.start()

    def stop(self) -> None:
        self._stop_event.set()
        if self._thread is not None:
            self._thread.join(timeout=3.0)

    def _run_loop(self) -> None:
        from kafka import KafkaConsumer, KafkaProducer

        while not self._stop_event.is_set():
            consumer = None
            producer = None
            try:
                consumer = KafkaConsumer(
                    self.requested_topic,
                    bootstrap_servers=self.bootstrap_servers,
                    group_id=self.group_id,
                    auto_offset_reset="earliest",
                    enable_auto_commit=True,
                    consumer_timeout_ms=1000,
                    value_deserializer=lambda v: json.loads(v.decode("utf-8")),
                )
                producer = KafkaProducer(
                    bootstrap_servers=self.bootstrap_servers,
                    value_serializer=lambda v: json.dumps(v).encode("utf-8"),
                    key_serializer=lambda k: str(k).encode("utf-8"),
                )
                logger.info(
                    "KafkaScoringWorker connected to %s (consuming %s -> %s)",
                    self.bootstrap_servers,
                    self.requested_topic,
                    self.completed_topic,
                )

                while not self._stop_event.is_set():
                    for msg in consumer:
                        if self._stop_event.is_set():
                            break
                        completed = process_scoring_request_event(
                            msg.value,
                            self.model,
                            self.store,
                            self.idempotency_cache,
                        )
                        if completed is not None:
                            producer.send(
                                self.completed_topic,
                                key=completed["claimId"],
                                value=completed,
                            )
                            producer.flush()
            except Exception as exc:
                logger.warning("KafkaScoringWorker error (%s); retrying in 5s...", exc)
                time.sleep(5)
            finally:
                if consumer is not None:
                    try:
                        consumer.close()
                    except Exception:
                        pass
                if producer is not None:
                    try:
                        producer.close()
                    except Exception:
                        pass
