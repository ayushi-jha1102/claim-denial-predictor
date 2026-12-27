"""FastAPI service for Phase 2 ML risk scoring, SHAP factors, and pgvector policy RAG."""

from __future__ import annotations

from contextlib import asynccontextmanager
from typing import Any

from fastapi import FastAPI
from pydantic import BaseModel, Field

from app.model import ClaimRiskModel
from app.policy_rag import (
    PolicyVectorStore,
    build_policy_query,
    create_embedder,
    generate_explanation,
)
from app.synthetic_data import extract_features_from_payload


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
    get_model()
    get_vector_store()
    yield


app = FastAPI(
    title="Claim Denial Predictor ML Service",
    version="0.2.0",
    description="Phase 2 XGBoost + SHAP + pgvector Policy RAG (synthetic data only)",
    lifespan=lifespan,
)


@app.get("/health")
def health() -> dict[str, Any]:
    model = get_model()
    store = get_vector_store()
    return {
        "status": "ok",
        "vectorStoreBackend": store.store_backend,
        "testRecall": model.metrics.test_recall,
        "testPrecision": model.metrics.test_precision,
        "testSize": model.metrics.test_size,
    }


@app.get("/metrics")
def metrics() -> dict[str, Any]:
    return get_model().metrics.to_dict()


@app.post("/score")
def score_claim(request: ClaimScoreRequest) -> dict[str, Any]:
    model = get_model()
    store = get_vector_store()
    payload = request.model_dump()

    features_df = extract_features_from_payload(payload)
    score_result = model.score(features_df, top_k=5)

    should_explain = bool(score_result["flagged"] or request.ruleFlagged)
    passages = []
    explanation = None
    explanation_mode = "NOT_FLAGGED"

    if should_explain:
        query = build_policy_query(payload, score_result["topShapFactors"])
        passages = store.search(query, top_k=3)
        explanation, explanation_mode = generate_explanation(payload, score_result, passages)

    return {
        "available": True,
        "fallbackReason": None,
        "riskScore": score_result["riskScore"],
        "probability": score_result["probability"],
        "threshold": score_result["threshold"],
        "flagged": score_result["flagged"],
        "riskLevel": score_result["riskLevel"],
        "topShapFactors": score_result["topShapFactors"],
        "policyCitations": [p.to_dict() for p in passages],
        "explanation": explanation,
        "explanationMode": explanation_mode,
        "vectorStoreBackend": store.store_backend,
        "modelMetrics": score_result["modelMetrics"],
    }
