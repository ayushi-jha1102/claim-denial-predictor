package com.claimdenial.rules;

import com.claimdenial.model.Claim;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.Optional;

@Component
public class DuplicateClaimRule implements DenialRule {

    public static final String RULE_CODE = "DUPLICATE_CLAIM";

    @Override
    public Optional<RuleFinding> evaluate(ClaimEvaluationContext context) {
        Claim current = context.claim();
        Optional<Claim> duplicate = context.existingClaims().stream()
                .filter(other -> !Objects.equals(other.getId(), current.getId()))
                .filter(other -> isDuplicate(current, other))
                .findFirst();

        if (duplicate.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(new RuleFinding(
                RULE_CODE,
                "Duplicate Claim",
                "ERROR",
                35,
                "Duplicate claim detected matching " + duplicate.get().getClaimNumber()
                        + " for same patient, procedure, service date, and provider.",
                "serviceDate"
        ));
    }

    private boolean isDuplicate(Claim a, Claim b) {
        return Objects.equals(a.getPatientId(), b.getPatientId())
                && equalsIgnoreCase(a.getProcedureCode(), b.getProcedureCode())
                && Objects.equals(a.getServiceDate(), b.getServiceDate())
                && equalsIgnoreCase(a.getProviderNpi(), b.getProviderNpi());
    }

    private boolean equalsIgnoreCase(String s1, String s2) {
        return s1 != null && s2 != null && s1.equalsIgnoreCase(s2);
    }
}
