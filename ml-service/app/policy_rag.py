"""Policy RAG module: sentence-transformers embeddings, PostgreSQL pgvector store, and LLM explanations."""

from __future__ import annotations

import hashlib
import logging
import os
from dataclasses import dataclass
from typing import Any, Protocol

import httpx
import numpy as np

from app.policy_docs import SYNTHETIC_POLICY_PASSAGES, PolicyPassage

logger = logging.getLogger(__name__)

EMBEDDING_DIM = 384
DEFAULT_EMBEDDING_MODEL = "sentence-transformers/all-MiniLM-L6-v2"


class Embedder(Protocol):
    def embed(self, texts: list[str]) -> list[list[float]]:
        ...


class SentenceTransformerEmbedder:
    """Wraps sentence-transformers for 384-dim normalized embeddings."""

    def __init__(self, model_name: str = DEFAULT_EMBEDDING_MODEL) -> None:
        from sentence_transformers import SentenceTransformer

        self._model = SentenceTransformer(model_name)

    def embed(self, texts: list[str]) -> list[list[float]]:
        vectors = self._model.encode(texts, normalize_embeddings=True)
        return [vec.tolist() for vec in vectors]


class DeterministicHashEmbedder:
    """Lightweight deterministic fallback embedder when USE_MOCK_EMBEDDINGS=true or offline."""

    def embed(self, texts: list[str]) -> list[list[float]]:
        results: list[list[float]] = []
        for text in texts:
            vec = np.zeros(EMBEDDING_DIM, dtype=np.float32)
            for token in text.lower().split():
                digest = hashlib.sha256(token.encode("utf-8")).digest()
                idx = int.from_bytes(digest[:2], "big") % EMBEDDING_DIM
                sign = 1.0 if (digest[2] % 2 == 0) else -1.0
                vec[idx] += sign
            norm = float(np.linalg.norm(vec))
            if norm > 0:
                vec = vec / norm
            results.append(vec.tolist())
        return results


def create_embedder() -> Embedder:
    if os.getenv("USE_MOCK_EMBEDDINGS", "false").lower() == "true":
        logger.info("Using DeterministicHashEmbedder (USE_MOCK_EMBEDDINGS=true)")
        return DeterministicHashEmbedder()
    try:
        model_name = os.getenv("EMBEDDING_MODEL", DEFAULT_EMBEDDING_MODEL)
        return SentenceTransformerEmbedder(model_name)
    except Exception as exc:
        logger.warning("Falling back to DeterministicHashEmbedder: %s", exc)
        return DeterministicHashEmbedder()


@dataclass(frozen=True)
class RetrievedPassage:
    policy_id: str
    title: str
    category: str
    content: str
    similarity: float

    def to_dict(self) -> dict[str, Any]:
        return {
            "policyId": self.policy_id,
            "title": self.title,
            "category": self.category,
            "content": self.content,
            "similarity": round(self.similarity, 4),
        }


class PolicyVectorStore:
    """Stores synthetic policy passages in PostgreSQL pgvector with in-memory fallback."""

    def __init__(self, embedder: Embedder, database_url: str | None = None) -> None:
        self.embedder = embedder
        self.database_url = database_url if database_url is not None else os.getenv("DATABASE_URL", "")
        self.passages = list(SYNTHETIC_POLICY_PASSAGES)
        self._in_memory_embeddings: np.ndarray | None = None
        self.store_backend = "in_memory"
        self._initialize_store()

    def _initialize_store(self) -> None:
        texts = [f"{p.title}. {p.content}" for p in self.passages]
        embeddings = self.embedder.embed(texts)
        self._in_memory_embeddings = np.asarray(embeddings, dtype=np.float32)

        if not self.database_url:
            logger.info("DATABASE_URL not set; using in-memory policy vector store.")
            return

        try:
            import psycopg
            from pgvector.psycopg import register_vector

            with psycopg.connect(self.database_url, connect_timeout=3) as conn:
                conn.execute("CREATE EXTENSION IF NOT EXISTS vector")
                register_vector(conn)
                conn.execute(
                    f"""
                    CREATE TABLE IF NOT EXISTS policy_chunks (
                        policy_id VARCHAR(32) PRIMARY KEY,
                        title VARCHAR(160) NOT NULL,
                        category VARCHAR(64) NOT NULL,
                        content TEXT NOT NULL,
                        embedding vector({EMBEDDING_DIM}) NOT NULL
                    )
                    """
                )
                for passage, emb in zip(self.passages, embeddings):
                    conn.execute(
                        """
                        INSERT INTO policy_chunks (policy_id, title, category, content, embedding)
                        VALUES (%s, %s, %s, %s, %s)
                        ON CONFLICT (policy_id) DO UPDATE SET
                            title = EXCLUDED.title,
                            category = EXCLUDED.category,
                            content = EXCLUDED.content,
                            embedding = EXCLUDED.embedding
                        """,
                        (passage.policy_id, passage.title, passage.category, passage.content, emb),
                    )
                conn.commit()
            self.store_backend = "pgvector"
            logger.info("Synced %d synthetic policy passages to PostgreSQL pgvector.", len(self.passages))
        except Exception as exc:
            logger.warning("pgvector unavailable (%s); using in-memory policy vector store.", exc)
            self.store_backend = "in_memory"

    def search(self, query: str, top_k: int = 3) -> list[RetrievedPassage]:
        query_vec = self.embedder.embed([query])[0]

        if self.store_backend == "pgvector" and self.database_url:
            try:
                import psycopg
                from pgvector.psycopg import register_vector

                with psycopg.connect(self.database_url, connect_timeout=3) as conn:
                    register_vector(conn)
                    rows = conn.execute(
                        """
                        SELECT policy_id, title, category, content,
                               1 - (embedding <=> %s::vector) AS similarity
                        FROM policy_chunks
                        ORDER BY embedding <=> %s::vector
                        LIMIT %s
                        """,
                        (query_vec, query_vec, top_k),
                    ).fetchall()
                return [
                    RetrievedPassage(
                        policy_id=r[0],
                        title=r[1],
                        category=r[2],
                        content=r[3],
                        similarity=float(r[4]),
                    )
                    for r in rows
                ]
            except Exception as exc:
                logger.warning("pgvector query failed (%s); falling back to in-memory search.", exc)

        assert self._in_memory_embeddings is not None
        q = np.asarray(query_vec, dtype=np.float32)
        sims = self._in_memory_embeddings @ q
        top_indices = np.argsort(-sims)[:top_k]
        return [
            RetrievedPassage(
                policy_id=self.passages[int(i)].policy_id,
                title=self.passages[int(i)].title,
                category=self.passages[int(i)].category,
                content=self.passages[int(i)].content,
                similarity=float(sims[int(i)]),
            )
            for i in top_indices
        ]


def build_policy_query(claim_payload: dict[str, Any], top_shap_factors: list[dict[str, Any]]) -> str:
    """Build a semantic search query from pre-submission claim attributes and top SHAP drivers."""
    proc = claim_payload.get("procedureCode", "")
    diag = claim_payload.get("diagnosisCode", "")
    plan = claim_payload.get("planCode", "")
    driver_names = ", ".join(f["displayName"] for f in top_shap_factors[:3])
    return (
        f"AetherHealth Synthetic claim denial policy for procedure {proc}, diagnosis {diag}, "
        f"plan {plan}. Top risk factors: {driver_names}."
    )


def generate_explanation(
    claim_payload: dict[str, Any],
    score_result: dict[str, Any],
    passages: list[RetrievedPassage],
) -> tuple[str, str]:
    """Generate an explanation citing retrieved passages without altering the ML score.

    Returns (explanation_text, explanation_mode) where mode is 'LIVE', 'MOCK', or 'FALLBACK'.
    """
    api_key = os.getenv("LLM_API_KEY", "").strip()
    citations_str = ", ".join(f"[{p.policy_id}: {p.title}]" for p in passages)
    top_factors = score_result.get("topShapFactors", [])[:3]
    factors_summary = "; ".join(
        f"{f['displayName']}={f['featureValue']} ({f['direction']}, SHAP {f['shapValue']:+.3f})"
        for f in top_factors
    )

    if not api_key:
        mock_text = (
            f"[Mock LLM Mode — LLM_API_KEY not configured] "
            f"ML risk score is {score_result['riskScore']}/100 (probability {score_result['probability']:.2%}, "
            f"threshold {score_result['threshold']:.2%}). "
            f"Key SHAP drivers: {factors_summary}. "
            f"Relevant AetherHealth Synthetic policies: {citations_str}. "
            f"Review the cited policy sections before submitting claim for procedure "
            f"{claim_payload.get('procedureCode')} with diagnosis {claim_payload.get('diagnosisCode')}."
        )
        return mock_text, "MOCK"

    api_url = os.getenv("LLM_API_URL", "https://api.openai.com/v1/chat/completions").strip()
    model_name = os.getenv("LLM_MODEL", "gpt-4o-mini").strip()

    passage_block = "\n".join(f"[{p.policy_id}] {p.title}: {p.content}" for p in passages)
    prompt = (
        "You are a healthcare claims pre-submission assistant for synthetic payer AetherHealth Synthetic. "
        "Explain why this claim was flagged using ONLY the provided ML score, SHAP drivers, and policy passages. "
        "Cite policy IDs like [POL-01]. Do NOT invent or change the risk score.\n\n"
        f"Claim: procedure={claim_payload.get('procedureCode')}, diagnosis={claim_payload.get('diagnosisCode')}, "
        f"amountCents={claim_payload.get('amountCents')}, plan={claim_payload.get('planCode')}\n"
        f"ML Score: {score_result['riskScore']}/100 (prob={score_result['probability']}, threshold={score_result['threshold']})\n"
        f"Top SHAP Drivers: {factors_summary}\n\n"
        f"Retrieved Policy Passages:\n{passage_block}"
    )

    try:
        with httpx.Client(timeout=8.0) as client:
            resp = client.post(
                api_url,
                headers={"Authorization": f"Bearer {api_key}", "Content-Type": "application/json"},
                json={
                    "model": model_name,
                    "messages": [{"role": "user", "content": prompt}],
                    "temperature": 0.2,
                    "max_tokens": 260,
                },
            )
            resp.raise_for_status()
            data = resp.json()
            content = data["choices"][0]["message"]["content"].strip()
            return content, "LIVE"
    except Exception as exc:
        logger.warning("LLM API call failed (%s); using fallback explanation.", exc)
        fallback_text = (
            f"[Fallback Explanation — LLM API call failed] "
            f"ML risk score is {score_result['riskScore']}/100. "
            f"Top SHAP drivers: {factors_summary}. "
            f"Cited policies: {citations_str}."
        )
        return fallback_text, "FALLBACK"
