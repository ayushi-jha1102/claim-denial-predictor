package com.claimdenial.rules;

import com.claimdenial.model.Claim;
import com.claimdenial.model.Coverage;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class InactiveCoverageRuleTest {

    private final InactiveCoverageRule rule = new InactiveCoverageRule();

    @Test
    void passesWhenCoverageIsActiveOnServiceDate() {
        Claim claim = buildClaim(LocalDate.of(2026, 10, 15));
        Coverage coverage = buildCoverage("ACTIVE", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        Optional<RuleFinding> finding = rule.evaluate(new ClaimEvaluationContext(claim, List.of(coverage), List.of(), List.of()));

        assertTrue(finding.isEmpty());
    }

    @Test
    void flagsWhenCoverageIsInactive() {
        Claim claim = buildClaim(LocalDate.of(2026, 10, 15));
        Coverage coverage = buildCoverage("INACTIVE", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        Optional<RuleFinding> finding = rule.evaluate(new ClaimEvaluationContext(claim, List.of(coverage), List.of(), List.of()));

        assertTrue(finding.isPresent());
        assertEquals(InactiveCoverageRule.RULE_CODE, finding.get().ruleCode());
        assertEquals("Inactive Coverage", finding.get().denialReason());
    }

    @Test
    void flagsWhenServiceDateOutsideCoverageDates() {
        Claim claim = buildClaim(LocalDate.of(2027, 1, 5));
        Coverage coverage = buildCoverage("ACTIVE", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        Optional<RuleFinding> finding = rule.evaluate(new ClaimEvaluationContext(claim, List.of(coverage), List.of(), List.of()));

        assertTrue(finding.isPresent());
        assertEquals(InactiveCoverageRule.RULE_CODE, finding.get().ruleCode());
    }

    private Claim buildClaim(LocalDate serviceDate) {
        Claim c = new Claim();
        c.setId(1L);
        c.setPatientId(1L);
        c.setServiceDate(serviceDate);
        return c;
    }

    private Coverage buildCoverage(String status, LocalDate from, LocalDate to) {
        Coverage cov = new Coverage();
        cov.setPatientId(1L);
        cov.setInsurerName(SyntheticCodeCatalog.INSURER_NAME);
        cov.setPlanCode("AETH-GOLD-01");
        cov.setStatus(status);
        cov.setEffectiveFrom(from);
        cov.setEffectiveTo(to);
        return cov;
    }
}
