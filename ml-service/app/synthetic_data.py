"""Synthetic pre-submission claim generator and feature extractor.

All data is 100% synthetic for AetherHealth Synthetic.
Strictly uses pre-submission features only (never outcome/adjudication fields).
"""

from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Any

import numpy as np
import pandas as pd

PROCEDURE_CATALOG: dict[str, dict[str, Any]] = {
    "SYN-1001": {"idx": 0, "prior_auth_required": 0, "median_dollars": 220.0, "compat": {"SDX-M17"}},
    "SYN-2002": {"idx": 1, "prior_auth_required": 1, "median_dollars": 450.0, "compat": {"SDX-I20"}},
    "SYN-3003": {"idx": 2, "prior_auth_required": 1, "median_dollars": 680.0, "compat": {"SDX-M54"}},
    "SYN-4004": {"idx": 3, "prior_auth_required": 0, "median_dollars": 180.0, "compat": {"SDX-E11", "SDX-I20"}},
    "SYN-5005": {"idx": 4, "prior_auth_required": 1, "median_dollars": 820.0, "compat": {"SDX-E11", "SDX-J06"}},
}

DIAGNOSIS_INDEX: dict[str, int] = {
    "SDX-M17": 0,
    "SDX-I20": 1,
    "SDX-M54": 2,
    "SDX-E11": 3,
    "SDX-J06": 4,
}

PLAN_TIER_INDEX: dict[str, int] = {
    "AETH-GOLD-01": 0,
    "AETH-SILVER-02": 1,
    "AETH-BRONZE-03": 2,
}

FEATURE_COLUMNS: list[str] = [
    "patient_age_years",
    "coverage_active",
    "coverage_tenure_days",
    "prior_auth_required",
    "prior_auth_valid",
    "diagnosis_procedure_compatible",
    "is_duplicate_claim",
    "amount_dollars",
    "amount_to_proc_median_ratio",
    "submission_lag_days",
    "service_day_of_week",
    "provider_historical_denial_rate",
    "patient_recent_claim_count_30d",
    "procedure_code_idx",
    "diagnosis_code_idx",
    "plan_tier_idx",
]

FEATURE_DISPLAY_NAMES: dict[str, str] = {
    "patient_age_years": "Patient Age (years)",
    "coverage_active": "Active Coverage on Service Date",
    "coverage_tenure_days": "Coverage Tenure (days)",
    "prior_auth_required": "Prior Auth Required",
    "prior_auth_valid": "Valid Prior Auth Present",
    "diagnosis_procedure_compatible": "Diagnosis-Procedure Compatible",
    "is_duplicate_claim": "Potential Duplicate Claim",
    "amount_dollars": "Billed Amount ($)",
    "amount_to_proc_median_ratio": "Amount / Procedure Median Ratio",
    "submission_lag_days": "Submission Lag (days)",
    "service_day_of_week": "Service Day of Week",
    "provider_historical_denial_rate": "Provider Historical Denial Rate",
    "patient_recent_claim_count_30d": "Patient 30-Day Claim Count",
    "procedure_code_idx": "Procedure Code",
    "diagnosis_code_idx": "Diagnosis Code",
    "plan_tier_idx": "Plan Tier",
}


@dataclass(frozen=True)
class DatasetSplits:
    X_train: pd.DataFrame
    y_train: np.ndarray
    X_val: pd.DataFrame
    y_val: np.ndarray
    X_test: pd.DataFrame
    y_test: np.ndarray


def _sigmoid(x: float) -> float:
    return 1.0 / (1.0 + math.exp(-max(-20.0, min(20.0, x))))


def generate_synthetic_claims(n_samples: int = 5000, random_state: int = 42) -> tuple[pd.DataFrame, np.ndarray]:
    """Generate synthetic pre-submission claims with rule signals, non-rule patterns, and label noise."""
    rng = np.random.default_rng(random_state)
    proc_codes = list(PROCEDURE_CATALOG.keys())
    diag_codes = list(DIAGNOSIS_INDEX.keys())
    plan_codes = list(PLAN_TIER_INDEX.keys())

    rows: list[dict[str, float]] = []
    labels: list[int] = []

    for _ in range(n_samples):
        proc = str(rng.choice(proc_codes, p=[0.24, 0.22, 0.18, 0.20, 0.16]))
        proc_meta = PROCEDURE_CATALOG[proc]

        # 88% compatible diagnosis, 12% mismatch
        if rng.random() < 0.88:
            diag = str(rng.choice(list(proc_meta["compat"])))
        else:
            incompat = [d for d in diag_codes if d not in proc_meta["compat"]]
            diag = str(rng.choice(incompat))

        plan = str(rng.choice(plan_codes, p=[0.45, 0.35, 0.20]))
        patient_age = int(np.clip(rng.normal(48, 17), 18, 89))
        coverage_active = int(rng.random() < 0.90)
        coverage_tenure_days = int(np.clip(rng.exponential(360), 5, 1800)) if coverage_active else int(rng.integers(0, 90))

        prior_auth_req = int(proc_meta["prior_auth_required"])
        if prior_auth_req:
            prior_auth_valid = int(rng.random() < 0.82)
        else:
            prior_auth_valid = int(rng.random() < 0.20)

        dx_proc_compat = int(diag in proc_meta["compat"])
        is_duplicate = int(rng.random() < 0.06)

        # Log-normal billed amount around procedure median with occasional high outliers
        median_amt = float(proc_meta["median_dollars"])
        ratio = float(np.clip(rng.lognormal(mean=0.0, sigma=0.38), 0.45, 3.2))
        amount_dollars = round(median_amt * ratio, 2)

        # Submission lag: mostly 1-45 days, tail up to 210 days
        if rng.random() < 0.84:
            submission_lag = int(rng.integers(0, 45))
        else:
            submission_lag = int(rng.integers(45, 210))

        service_dow = int(rng.integers(0, 7))
        provider_denial_rate = round(float(np.clip(rng.beta(2.0, 11.0), 0.02, 0.45)), 4)
        recent_claims_30d = int(rng.poisson(1.6))

        # Latent denial logit combining the 4 core rules + non-rule clinical/billing patterns
        logit = -3.35

        # 4 core rule signals (strong but not 100% deterministic due to payer overrides/noise)
        if coverage_active == 0:
            logit += 3.6
        if prior_auth_req == 1 and prior_auth_valid == 0:
            logit += 3.2
        if dx_proc_compat == 0:
            logit += 2.9
        if is_duplicate == 1:
            logit += 3.1

        # Patterns beyond the 4 rules
        if submission_lag > 90:
            logit += 2.4 + 0.015 * (submission_lag - 90)
        elif submission_lag > 60:
            logit += 0.8

        if ratio > 1.75:
            logit += 1.6 + 0.7 * (ratio - 1.75)
            if PLAN_TIER_INDEX[plan] == 2:  # Bronze plan scrutinizes high-dollar outliers more
                logit += 0.9

        if recent_claims_30d >= 4 and proc in {"SYN-3003", "SYN-5005"}:
            logit += 1.9

        if provider_denial_rate > 0.20:
            logit += 3.5 * (provider_denial_rate - 0.15)

        if patient_age >= 68 and proc in {"SYN-2002", "SYN-5005"} and ratio > 1.4:
            logit += 0.95

        # Mild protective factor for long-tenured Gold members
        if PLAN_TIER_INDEX[plan] == 0 and coverage_tenure_days > 365:
            logit -= 0.45

        # Add continuous adjudication noise + 3.5% irreducible label flip noise
        noisy_logit = logit + float(rng.normal(0.0, 0.45))
        prob = _sigmoid(noisy_logit)
        y = int(rng.random() < prob)
        if rng.random() < 0.035:
            y = 1 - y

        rows.append(
            {
                "patient_age_years": float(patient_age),
                "coverage_active": float(coverage_active),
                "coverage_tenure_days": float(coverage_tenure_days),
                "prior_auth_required": float(prior_auth_req),
                "prior_auth_valid": float(prior_auth_valid),
                "diagnosis_procedure_compatible": float(dx_proc_compat),
                "is_duplicate_claim": float(is_duplicate),
                "amount_dollars": float(amount_dollars),
                "amount_to_proc_median_ratio": round(ratio, 4),
                "submission_lag_days": float(submission_lag),
                "service_day_of_week": float(service_dow),
                "provider_historical_denial_rate": float(provider_denial_rate),
                "patient_recent_claim_count_30d": float(recent_claims_30d),
                "procedure_code_idx": float(proc_meta["idx"]),
                "diagnosis_code_idx": float(DIAGNOSIS_INDEX[diag]),
                "plan_tier_idx": float(PLAN_TIER_INDEX[plan]),
            }
        )
        labels.append(y)

    df = pd.DataFrame(rows, columns=FEATURE_COLUMNS)
    return df, np.array(labels, dtype=np.int32)


def split_dataset(
    n_samples: int = 5000,
    random_state: int = 42,
) -> DatasetSplits:
    """Create 60/20/20 train/val/test splits (test >= 1000 when n_samples >= 5000)."""
    X, y = generate_synthetic_claims(n_samples=n_samples, random_state=random_state)
    n_train = int(0.60 * n_samples)
    n_val = int(0.20 * n_samples)

    return DatasetSplits(
        X_train=X.iloc[:n_train].reset_index(drop=True),
        y_train=y[:n_train],
        X_val=X.iloc[n_train : n_train + n_val].reset_index(drop=True),
        y_val=y[n_train : n_train + n_val],
        X_test=X.iloc[n_train + n_val :].reset_index(drop=True),
        y_test=y[n_train + n_val :],
    )


def extract_features_from_payload(payload: dict[str, Any]) -> pd.DataFrame:
    """Convert a pre-submission claim JSON payload into a single-row feature DataFrame."""
    proc = str(payload.get("procedureCode", "SYN-1001")).strip().upper()
    diag = str(payload.get("diagnosisCode", "SDX-M17")).strip().upper()
    plan = str(payload.get("planCode", "AETH-GOLD-01")).strip().upper()

    proc_meta = PROCEDURE_CATALOG.get(proc, {"idx": 0, "prior_auth_required": 0, "median_dollars": 250.0, "compat": set()})
    amount_cents = int(payload.get("amountCents", 25000))
    amount_dollars = amount_cents / 100.0
    median_dollars = float(proc_meta["median_dollars"])
    ratio = amount_dollars / median_dollars if median_dollars > 0 else 1.0

    row = {
        "patient_age_years": float(payload.get("patientAgeYears", 45)),
        "coverage_active": float(1 if payload.get("coverageActive", True) else 0),
        "coverage_tenure_days": float(payload.get("coverageTenureDays", 365)),
        "prior_auth_required": float(proc_meta["prior_auth_required"]),
        "prior_auth_valid": float(1 if payload.get("priorAuthValid", True) else 0),
        "diagnosis_procedure_compatible": float(1 if diag in proc_meta["compat"] else 0),
        "is_duplicate_claim": float(1 if payload.get("isDuplicateClaim", False) else 0),
        "amount_dollars": float(round(amount_dollars, 2)),
        "amount_to_proc_median_ratio": float(round(ratio, 4)),
        "submission_lag_days": float(payload.get("submissionLagDays", 5)),
        "service_day_of_week": float(payload.get("serviceDayOfWeek", 2)),
        "provider_historical_denial_rate": float(payload.get("providerHistoricalDenialRate", 0.08)),
        "patient_recent_claim_count_30d": float(payload.get("patientRecentClaimCount30d", 1)),
        "procedure_code_idx": float(proc_meta["idx"]),
        "diagnosis_code_idx": float(DIAGNOSIS_INDEX.get(diag, 0)),
        "plan_tier_idx": float(PLAN_TIER_INDEX.get(plan, 0)),
    }
    return pd.DataFrame([row], columns=FEATURE_COLUMNS)
