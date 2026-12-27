"""Synthetic payer policy passages for AetherHealth Synthetic (no real payer or patient data)."""

from dataclasses import dataclass


@dataclass(frozen=True)
class PolicyPassage:
    policy_id: str
    title: str
    category: str
    content: str


SYNTHETIC_POLICY_PASSAGES: list[PolicyPassage] = [
    PolicyPassage(
        policy_id="POL-01",
        title="Active Coverage Requirement",
        category="ELIGIBILITY",
        content=(
            "AetherHealth Synthetic requires active member coverage on the exact date of service. "
            "Claims submitted for members with INACTIVE, TERMINATED, or out-of-window coverage dates "
            "are subject to automatic denial under Section 2.1."
        ),
    ),
    PolicyPassage(
        policy_id="POL-02",
        title="Prior Authorization Mandate",
        category="AUTHORIZATION",
        content=(
            "High-complexity procedures SYN-2002 (Cardiac Stress Panel), SYN-3003 (Spine Therapy), "
            "and SYN-5005 (Outpatient Infusion) require an APPROVED prior authorization valid on the "
            "service date. Expired or missing authorizations result in administrative denial."
        ),
    ),
    PolicyPassage(
        policy_id="POL-03",
        title="Diagnosis-Procedure Medical Necessity",
        category="MEDICAL_NECESSITY",
        content=(
            "Submitted diagnosis codes must align with approved clinical indications for the billed "
            "procedure. For example, SYN-1001 requires knee pain (SDX-M17), SYN-2002 requires chest pain "
            "(SDX-I20), and SYN-3003 requires back pain (SDX-M54)."
        ),
    ),
    PolicyPassage(
        policy_id="POL-04",
        title="Duplicate Claim Prevention",
        category="BILLING_INTEGRITY",
        content=(
            "Identical claims sharing the same member ID, procedure code, service date, and rendering "
            "provider NPI are flagged as potential duplicates and denied unless modifier documentation "
            "is attached prior to submission."
        ),
    ),
    PolicyPassage(
        policy_id="POL-05",
        title="Timely Filing Window",
        category="TIMELY_FILING",
        content=(
            "All pre-submission claims should be filed within 90 calendar days of the date of service. "
            "Claims with submission lag exceeding 90 days face elevated denial risk, and claims beyond "
            "180 days are denied for untimely filing."
        ),
    ),
    PolicyPassage(
        policy_id="POL-06",
        title="High-Dollar Claim Outlier Review",
        category="COST_CONTAINMENT",
        content=(
            "Billed amounts exceeding 1.75x the AetherHealth Synthetic procedure median fee schedule "
            "trigger pre-payment clinical review, particularly under AETH-BRONZE-03 or AETH-SILVER-02 "
            "benefit plans."
        ),
    ),
    PolicyPassage(
        policy_id="POL-07",
        title="High Utilization & Repeat Therapy Threshold",
        category="UTILIZATION",
        content=(
            "Members with 4 or more claims in a rolling 30-day window for outpatient therapy (SYN-3003) "
            "or infusion services (SYN-5005) require supplemental utilization review to verify ongoing "
            "medical necessity."
        ),
    ),
    PolicyPassage(
        policy_id="POL-08",
        title="Provider Historical Denial Audit",
        category="PROVIDER_COMPLIANCE",
        content=(
            "Rendering providers whose historical synthetic denial rate exceeds 20% are subject to "
            "enhanced pre-submission scrutiny on high-cost and prior-authorization-sensitive claims."
        ),
    ),
]
