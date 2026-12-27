"""XGBoost claim denial risk model with validation-set threshold tuning and SHAP explanations."""

from __future__ import annotations

from dataclasses import asdict, dataclass
from typing import Any

import numpy as np
import pandas as pd
import shap
from sklearn.metrics import precision_score, recall_score
from xgboost import XGBClassifier

from app.synthetic_data import (
    FEATURE_COLUMNS,
    FEATURE_DISPLAY_NAMES,
    split_dataset,
)


@dataclass(frozen=True)
class ModelMetrics:
    threshold: float
    val_recall: float
    val_precision: float
    test_recall: float
    test_precision: float
    test_size: int
    test_positive_rate: float

    def to_dict(self) -> dict[str, Any]:
        return asdict(self)


@dataclass(frozen=True)
class ShapFactor:
    feature: str
    display_name: str
    feature_value: float
    shap_value: float
    direction: str

    def to_dict(self) -> dict[str, Any]:
        return {
            "feature": self.feature,
            "displayName": self.display_name,
            "featureValue": round(self.feature_value, 4),
            "shapValue": round(self.shap_value, 4),
            "direction": self.direction,
        }


def _select_threshold_on_validation(
    y_val: np.ndarray,
    val_probs: np.ndarray,
    min_recall: float = 0.80,
    min_precision: float = 0.70,
) -> tuple[float, float, float]:
    """Select decision threshold solely on the validation set."""
    best_threshold = 0.50
    best_f1 = -1.0
    best_recall = 0.0
    best_precision = 0.0

    for thr in np.linspace(0.15, 0.85, 71):
        preds = (val_probs >= thr).astype(int)
        rec = float(recall_score(y_val, preds, zero_division=0))
        prec = float(precision_score(y_val, preds, zero_division=0))
        if rec >= min_recall and prec >= min_precision:
            f1 = (2 * prec * rec) / (prec + rec) if (prec + rec) > 0 else 0.0
            if f1 > best_f1:
                best_f1 = f1
                best_threshold = float(round(thr, 3))
                best_recall = rec
                best_precision = prec

    # Fallback: maximize F1 if no threshold simultaneously met both targets
    if best_f1 < 0.0:
        for thr in np.linspace(0.15, 0.85, 71):
            preds = (val_probs >= thr).astype(int)
            rec = float(recall_score(y_val, preds, zero_division=0))
            prec = float(precision_score(y_val, preds, zero_division=0))
            f1 = (2 * prec * rec) / (prec + rec) if (prec + rec) > 0 else 0.0
            if f1 > best_f1:
                best_f1 = f1
                best_threshold = float(round(thr, 3))
                best_recall = rec
                best_precision = prec

    return best_threshold, best_recall, best_precision


class ClaimRiskModel:
    """Encapsulates the trained XGBoost model, validation threshold, and SHAP TreeExplainer."""

    def __init__(self, n_samples: int = 5000, random_state: int = 42) -> None:
        splits = split_dataset(n_samples=n_samples, random_state=random_state)

        self.classifier = XGBClassifier(
            n_estimators=180,
            max_depth=4,
            learning_rate=0.06,
            subsample=0.85,
            colsample_bytree=0.85,
            reg_lambda=1.5,
            random_state=random_state,
            eval_metric="logloss",
        )
        self.classifier.fit(splits.X_train, splits.y_train)

        # Tune threshold ONLY on validation set
        val_probs = self.classifier.predict_proba(splits.X_val)[:, 1]
        threshold, val_rec, val_prec = _select_threshold_on_validation(splits.y_val, val_probs)
        self.threshold = threshold

        # Evaluate ONCE on held-out test set (>= 1000 claims)
        test_probs = self.classifier.predict_proba(splits.X_test)[:, 1]
        test_preds = (test_probs >= self.threshold).astype(int)
        test_rec = float(recall_score(splits.y_test, test_preds, zero_division=0))
        test_prec = float(precision_score(splits.y_test, test_preds, zero_division=0))

        self.metrics = ModelMetrics(
            threshold=round(self.threshold, 3),
            val_recall=round(val_rec, 4),
            val_precision=round(val_prec, 4),
            test_recall=round(test_rec, 4),
            test_precision=round(test_prec, 4),
            test_size=int(len(splits.y_test)),
            test_positive_rate=round(float(np.mean(splits.y_test)), 4),
        )

        self.explainer = shap.TreeExplainer(self.classifier)

    def score(self, features_df: pd.DataFrame, top_k: int = 5) -> dict[str, Any]:
        """Score a single-row pre-submission feature DataFrame and return risk + SHAP factors."""
        prob = float(self.classifier.predict_proba(features_df[FEATURE_COLUMNS])[:, 1][0])
        risk_score = int(round(prob * 100))
        flagged = prob >= self.threshold

        if risk_score >= 65 or (flagged and prob >= 0.65):
            risk_level = "HIGH"
        elif flagged or risk_score >= 35:
            risk_level = "MEDIUM"
        else:
            risk_level = "LOW"

        shap_vals = self.explainer.shap_values(features_df[FEATURE_COLUMNS])
        if isinstance(shap_vals, list):
            row_shap = np.asarray(shap_vals[-1])[0]
        else:
            row_shap = np.asarray(shap_vals)[0]

        factors: list[ShapFactor] = []
        row_values = features_df[FEATURE_COLUMNS].iloc[0]
        for idx, col in enumerate(FEATURE_COLUMNS):
            sv = float(row_shap[idx])
            factors.append(
                ShapFactor(
                    feature=col,
                    display_name=FEATURE_DISPLAY_NAMES.get(col, col),
                    feature_value=float(row_values[col]),
                    shap_value=sv,
                    direction="INCREASES_RISK" if sv >= 0 else "DECREASES_RISK",
                )
            )

        factors.sort(key=lambda f: abs(f.shap_value), reverse=True)
        top_factors = [f.to_dict() for f in factors[:top_k]]

        return {
            "riskScore": risk_score,
            "probability": round(prob, 4),
            "threshold": self.threshold,
            "flagged": flagged,
            "riskLevel": risk_level,
            "topShapFactors": top_factors,
            "modelMetrics": self.metrics.to_dict(),
        }
