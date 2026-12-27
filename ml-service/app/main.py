"""FastAPI service + Kafka scoring worker for Phase 3 ML risk scoring, SHAP, and pgvector Policy RAG."""

from __future__ import annotations

from contextlib import asynccontextmanager
from typing import Any

from fastapi import FastAPI
from pydantic import BaseModel, Field

from app.kafka_worker import KafkaScoringWorker
from app.model import ClaimRiskModel
from app.policy_rag import PolicyVectorStore, create_embedder
from app.scoring_service import score_and_explain


class ClaimScoreRequest(BaseModel):
    procedureCode: str = Field(..., min_length=1)
    diagnosisCode: str = Field(..., min_length=1)
    amountCents: int = Field(..., gt=0)
    planCode: str = "AETH-GOLD-01"
    patientAgeYears: int = 45
    coverageActive: bool = True
    coverageTenureDays: int = 365
    priorAuthValid: bool = True
    isDuplicateClaim: bool = False
    submissionLagDays: int = 5
    serviceDayOfWeek: int = 2
    providerHistoricalDenialRate: float = 0.08
    patientRecentClaimCount30d: int = 1
    ruleFlagged: bool = False


class ServiceState:
    model: ClaimRiskModel | None = None
    vector_store: PolicyVectorStore | None = None
    kafka_worker: KafkaScoringWorker | None = None


state = ServiceState()


def get_model() -> ClaimRiskModel:
    if state.model is None:
        state.model = ClaimRiskModel()
    return state.model


def get_vector_store() -> PolicyVectorStore:
    if state.vector_store is None:
        state.vector_store = PolicyVectorStore(embedder=create_embedder())
    return state.vector_store


@asynccontextmanager
async def lifespan(_: FastAPI):
    model = get_model()
    store = get_vector_store()
    state.kafka_worker = KafkaScoringWorker(model=model, store=store)
    state.kafka_worker.start()
    try:
        yield
    finally:
        if state.kafka_worker is not None:
            state.kafka_worker.stop()


app = FastAPI(
    title="Claim Denial Predictor ML Service",
    version="0.3.0",
    description="Phase 3 Kafka + XGBoost + SHAP + pgvector Policy RAG (synthetic data only)",
    lifespan=lifespan,
)


@app.get("/health")
def health() -> dict[str, Any]:
    model = get_model()
    store = get_vector_store()
    return {
        "status": "ok",
        "vectorStoreBackend": store.store_backend,
        "kafkaEnabled": state.kafka_worker.enabled if state.kafka_worker else False,
        "testRecall": model.metrics.test_recall,
        "testPrecision": model.metrics.test_precision,
        "testSize": model.metrics.test_size,
    }


@app.get("/metrics")
def metrics() -> dict[str, Any]:
    return get_model().metrics.to_dict()


@app.post("/score")
def score_claim(request: ClaimScoreRequest) -> dict[str, Any]:
    return score_and_explain(request.model_dump(), get_model(), get_vector_store())
