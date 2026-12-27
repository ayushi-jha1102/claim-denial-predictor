package com.claimdenial.rules;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ClaimRuleEngine {

    public record EvaluationResult(
            int riskScore,
            String riskLevel,
            boolean passed,
            List<RuleFinding> findings
    ) {}

    private final List<DenialRule> rules;

    public ClaimRuleEngine(List<DenialRule> rules) {
        this.rules = rules;
    }

    public EvaluationResult evaluate(ClaimEvaluationContext context) {
        List<RuleFinding> findings = rules.stream()
                .map(rule -> rule.evaluate(context))
                .flatMap(Optional::stream)
                .toList();

        int rawScore = findings.stream().mapToInt(RuleFinding::scoreImpact).sum();
        int riskScore = Math.min(100, rawScore);
        String riskLevel = riskScore == 0 ? "LOW" : (riskScore < 40 ? "MEDIUM" : "HIGH");
        boolean passed = findings.isEmpty();

        return new EvaluationResult(riskScore, riskLevel, passed, findings);
    }
}
