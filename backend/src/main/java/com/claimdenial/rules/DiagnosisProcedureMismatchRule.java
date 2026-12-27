package com.claimdenial.rules;

import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class DiagnosisProcedureMismatchRule implements DenialRule {

    public static final String RULE_CODE = "DIAGNOSIS_PROCEDURE_MISMATCH";

    @Override
    public Optional<RuleFinding> evaluate(ClaimEvaluationContext context) {
        String procedureCode = context.claim().getProcedureCode();
        String diagnosisCode = context.claim().getDiagnosisCode();

        if (!SyntheticCodeCatalog.isKnownProcedure(procedureCode)) {
            return Optional.of(new RuleFinding(
                    RULE_CODE,
                    "Diagnosis and Procedure Mismatch",
                    "ERROR",
                    30,
                    "Procedure code " + procedureCode + " is not a recognized synthetic procedure code.",
                    "procedureCode"
            ));
        }

        if (SyntheticCodeCatalog.isCompatible(procedureCode, diagnosisCode)) {
            return Optional.empty();
        }

        return Optional.of(new RuleFinding(
                RULE_CODE,
                "Diagnosis and Procedure Mismatch",
                "ERROR",
                30,
                "Diagnosis " + diagnosisCode + " is not compatible with procedure " + procedureCode + ".",
                "diagnosisCode"
        ));
    }
}
