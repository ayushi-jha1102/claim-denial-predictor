package com.claimdenial.dto;

public record ScoringCompletedEvent(
        String eventId,
        Long claimId,
        Long checkHistoryId,
        MlAnalysisResponse mlAnalysis
) {}
