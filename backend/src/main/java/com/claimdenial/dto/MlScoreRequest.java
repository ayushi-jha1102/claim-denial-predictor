package com.claimdenial.dto;

public record MlScoreRequest(
        String procedureCode,
        String diagnosisCode,
        Integer amountCents,
        String planCode,
        Integer patientAgeYears,
        Boolean coverageActive,
        Integer coverageTenureDays,
        Boolean priorAuthValid,
        Boolean isDuplicateClaim,
        Integer submissionLagDays,
        Integer serviceDayOfWeek,
        Double providerHistoricalDenialRate,
        Integer patientRecentClaimCount30d,
        Boolean ruleFlagged
) {}
