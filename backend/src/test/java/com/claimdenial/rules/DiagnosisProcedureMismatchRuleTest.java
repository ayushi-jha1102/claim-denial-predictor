package com.claimdenial.rules;

import com.claimdenial.model.Claim;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DiagnosisProcedureMismatchRuleTest {

    private final DiagnosisProcedureMismatchRule rule = new DiagnosisProcedureMismatchRule();

    @Test
    void passesWhenDiagnosisMatchesProcedure() {
        Claim claim = new Claim();
        claim.setProcedureCode("SYN-1001");
        claim.setDiagnosisCode("SDX-M17");

        Optional<RuleFinding> finding = rule.evaluate(new ClaimEvaluationContext(claim, List.of(), List.of(), List.of()));

        assertTrue(finding.isEmpty());
    }

    @Test
    void flagsWhenDiagnosisDoesNotMatchProcedure() {
        Claim claim = new Claim();
        claim.setProcedureCode("SYN-1001");
        claim.setDiagnosisCode("SDX-J06");

        Optional<RuleFinding> finding = rule.evaluate(new ClaimEvaluationContext(claim, List.of(), List.of(), List.of()));

        assertTrue(finding.isPresent());
        assertEquals(DiagnosisProcedureMismatchRule.RULE_CODE, finding.get().ruleCode());
        assertEquals("Diagnosis and Procedure Mismatch", finding.get().denialReason());
    }
}
