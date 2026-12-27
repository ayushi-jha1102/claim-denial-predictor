package com.claimdenial.rules;

import com.claimdenial.model.Coverage;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Optional;

@Component
public class InactiveCoverageRule implements DenialRule {

    public static final String RULE_CODE = "INACTIVE_COVERAGE";

    @Override
    public Optional<RuleFinding> evaluate(ClaimEvaluationContext context) {
        LocalDate serviceDate = context.claim().getServiceDate();
        boolean hasActiveCoverage = context.coverages().stream()
                .anyMatch(c -> isCoverageActiveOn(c, serviceDate));

        if (hasActiveCoverage) {
            return Optional.empty();
        }

        return Optional.of(new RuleFinding(
                RULE_CODE,
                "Inactive Coverage",
                "ERROR",
                40,
                "Patient does not have ACTIVE " + SyntheticCodeCatalog.INSURER_NAME + " coverage on " + serviceDate + ".",
                "patientId"
        ));
    }

    private boolean isCoverageActiveOn(Coverage coverage, LocalDate serviceDate) {
        if (!SyntheticCodeCatalog.INSURER_NAME.equalsIgnoreCase(coverage.getInsurerName())) {
            return false;
        }
        if (!"ACTIVE".equalsIgnoreCase(coverage.getStatus())) {
            return false;
        }
        boolean afterStart = !serviceDate.isBefore(coverage.getEffectiveFrom());
        boolean beforeEnd = coverage.getEffectiveTo() == null || !serviceDate.isAfter(coverage.getEffectiveTo());
        return afterStart && beforeEnd;
    }
}
