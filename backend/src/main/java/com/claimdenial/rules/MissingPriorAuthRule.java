package com.claimdenial.rules;

import com.claimdenial.model.Authorization;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Optional;

@Component
public class MissingPriorAuthRule implements DenialRule {

    public static final String RULE_CODE = "MISSING_PRIOR_AUTH";

    @Override
    public Optional<RuleFinding> evaluate(ClaimEvaluationContext context) {
        String procedureCode = context.claim().getProcedureCode();
        if (!SyntheticCodeCatalog.requiresPriorAuth(procedureCode)) {
            return Optional.empty();
        }

        LocalDate serviceDate = context.claim().getServiceDate();
        boolean hasValidAuth = context.authorizations().stream()
                .anyMatch(auth -> isAuthorizationValid(auth, procedureCode, serviceDate));

        if (hasValidAuth) {
            return Optional.empty();
        }

        return Optional.of(new RuleFinding(
                RULE_CODE,
                "Missing Prior Authorization",
                "ERROR",
                35,
                "Procedure " + procedureCode + " requires an APPROVED prior authorization valid on " + serviceDate + ".",
                "procedureCode"
        ));
    }

    private boolean isAuthorizationValid(Authorization auth, String procedureCode, LocalDate serviceDate) {
        if (!procedureCode.equalsIgnoreCase(auth.getProcedureCode())) {
            return false;
        }
        if (!"APPROVED".equalsIgnoreCase(auth.getStatus())) {
            return false;
        }
        return !serviceDate.isBefore(auth.getValidFrom()) && !serviceDate.isAfter(auth.getValidTo());
    }
}
