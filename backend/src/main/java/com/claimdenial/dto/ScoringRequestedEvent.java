package com.claimdenial.dto;

public record ScoringRequestedEvent(
        String eventId,
        Long claimId,
        Long checkHistoryId,
        MlScoreRequest payload
) {}
