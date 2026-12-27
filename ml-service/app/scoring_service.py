"""Shared ML scoring + Policy RAG pipeline used by both FastAPI and Kafka worker."""

from __future__ import annotations

from typing import Any

from app.model import ClaimRiskModel
from app.policy_rag import (
    PolicyVectorStore,
    build_policy_query,
    generate_explanation,
)
from app.synthetic_data import extract_features_from_payload


def score_and_explain(
    payload: dict[str, Any],
    model: ClaimRiskModel,
    store: PolicyVectorStore,
) -> dict[str, Any]:
    """Run XGBoost + SHAP scoring and pgvector Policy RAG without altering the ML score."""
    features_df = extract_features_from_payload(payload)
    score_result = model.score(features_df, top_k=5)

    should_explain = bool(score_result["flagged"] or payload.get("ruleFlagged", False))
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


def unavailable_ml_response(reason: str) -> dict[str, Any]:
    return {
        "available": False,
        "fallbackReason": reason,
        "riskScore": None,
        "probability": None,
        "threshold": None,
        "flagged": None,
        "riskLevel": None,
        "topShapFactors": [],
        "policyCitations": [],
        "explanation": None,
        "explanationMode": "ML_UNAVAILABLE",
        "vectorStoreBackend": None,
        "modelMetrics": None,
    }
