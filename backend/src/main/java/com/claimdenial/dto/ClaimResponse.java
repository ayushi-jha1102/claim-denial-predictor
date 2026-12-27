package com.claimdenial.dto;

import com.claimdenial.rules.RuleFinding;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record ClaimResponse(
        Long id,
        String claimNumber,
        Long patientId,
        String patientName,
        String memberId,
        String procedureCode,
        String diagnosisCode,
        LocalDate serviceDate,
        Integer amountCents,
        String providerNpi,
        String status,
        Integer latestScore,
        String latestRiskLevel,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<RuleFinding> latestFindings,
        String scoringStatus,
        MlAnalysisResponse mlAnalysis,
        List<CheckHistoryResponse> checkHistory
) {}
