package com.claimdenial.rules;

import com.claimdenial.model.Authorization;
import com.claimdenial.model.Claim;
import com.claimdenial.model.Coverage;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ClaimRuleEngineTest {

    private final ClaimRuleEngine engine = new ClaimRuleEngine(List.of(
            new InactiveCoverageRule(),
            new MissingPriorAuthRule(),
            new DiagnosisProcedureMismatchRule(),
            new DuplicateClaimRule()
    ));

    @Test
    void returnsPassedAndLowRiskWhenAllRulesPass() {
        Claim claim = new Claim();
        claim.setId(1L);
        claim.setPatientId(1L);
        claim.setProcedureCode("SYN-2002");
        claim.setDiagnosisCode("SDX-I20");
        claim.setServiceDate(LocalDate.of(2026, 10, 15));
        claim.setProviderNpi("NPI-SYN-1111");

        Coverage cov = new Coverage();
        cov.setPatientId(1L);
        cov.setInsurerName(SyntheticCodeCatalog.INSURER_NAME);
        cov.setStatus("ACTIVE");
        cov.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        cov.setEffectiveTo(LocalDate.of(2026, 12, 31));

        Authorization auth = new Authorization();
        auth.setPatientId(1L);
        auth.setProcedureCode("SYN-2002");
        auth.setStatus("APPROVED");
        auth.setValidFrom(LocalDate.of(2026, 1, 1));
        auth.setValidTo(LocalDate.of(2026, 12, 31));

        ClaimRuleEngine.EvaluationResult result = engine.evaluate(
                new ClaimEvaluationContext(claim, List.of(cov), List.of(auth), List.of(claim))
        );

        assertTrue(result.passed());
        assertEquals(0, result.riskScore());
        assertEquals("LOW", result.riskLevel());
        assertTrue(result.findings().isEmpty());
    }

    @Test
    void capsScoreAt100WhenMultipleRulesFail() {
        Claim claim = new Claim();
        claim.setId(2L);
        claim.setPatientId(2L);
        claim.setProcedureCode("SYN-3003");
        claim.setDiagnosisCode("SDX-J06");
        claim.setServiceDate(LocalDate.of(2026, 10, 15));
        claim.setProviderNpi("NPI-SYN-1111");

        Claim duplicate = new Claim();
        duplicate.setId(1L);
        duplicate.setClaimNumber("CLM-SYN-0001");
        duplicate.setPatientId(2L);
        duplicate.setProcedureCode("SYN-3003");
        duplicate.setServiceDate(LocalDate.of(2026, 10, 15));
        duplicate.setProviderNpi("NPI-SYN-1111");

        ClaimRuleEngine.EvaluationResult result = engine.evaluate(
                new ClaimEvaluationContext(claim, List.of(), List.of(), List.of(duplicate))
        );

        assertFalse(result.passed());
        assertEquals(100, result.riskScore());
        assertEquals("HIGH", result.riskLevel());
        assertEquals(4, result.findings().size());
    }
}
