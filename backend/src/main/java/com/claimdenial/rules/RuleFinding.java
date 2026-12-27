package com.claimdenial.rules;

public record RuleFinding(
        String ruleCode,
        String denialReason,
        String severity,
        int scoreImpact,
        String message,
        String field
) {}
