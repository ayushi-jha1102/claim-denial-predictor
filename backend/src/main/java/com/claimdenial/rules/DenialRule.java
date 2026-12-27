package com.claimdenial.rules;

import java.util.Optional;

public interface DenialRule {
    Optional<RuleFinding> evaluate(ClaimEvaluationContext context);
}
