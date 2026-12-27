package com.claimdenial.dto;

import com.claimdenial.rules.RuleFinding;

import java.time.OffsetDateTime;
import java.util.List;

public record CheckHistoryResponse(
        Long id,
        OffsetDateTime checkedAt,
        int riskScore,
        String riskLevel,
        boolean passed,
        List<RuleFinding> findings,
        String scoringStatus,
        MlAnalysisResponse mlAnalysis,
        String checkedBy
) {}
