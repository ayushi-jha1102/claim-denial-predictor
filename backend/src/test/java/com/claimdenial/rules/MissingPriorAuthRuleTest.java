package com.claimdenial.rules;

import com.claimdenial.model.Authorization;
import com.claimdenial.model.Claim;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class MissingPriorAuthRuleTest {

    private final MissingPriorAuthRule rule = new MissingPriorAuthRule();

    @Test
    void passesWhenProcedureDoesNotRequirePriorAuth() {
        Claim claim = buildClaim("SYN-1001", LocalDate.of(2026, 10, 15));

        Optional<RuleFinding> finding = rule.evaluate(new ClaimEvaluationContext(claim, List.of(), List.of(), List.of()));

        assertTrue(finding.isEmpty());
    }

    @Test
    void passesWhenApprovedAuthCoversServiceDate() {
        Claim claim = buildClaim("SYN-2002", LocalDate.of(2026, 10, 15));
        Authorization auth = buildAuth("SYN-2002", "APPROVED", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        Optional<RuleFinding> finding = rule.evaluate(new ClaimEvaluationContext(claim, List.of(), List.of(auth), List.of()));

        assertTrue(finding.isEmpty());
    }

    @Test
    void flagsWhenPriorAuthIsMissing() {
        Claim claim = buildClaim("SYN-3003", LocalDate.of(2026, 10, 15));

        Optional<RuleFinding> finding = rule.evaluate(new ClaimEvaluationContext(claim, List.of(), List.of(), List.of()));

        assertTrue(finding.isPresent());
        assertEquals(MissingPriorAuthRule.RULE_CODE, finding.get().ruleCode());
        assertEquals("Missing Prior Authorization", finding.get().denialReason());
    }

    @Test
    void flagsWhenPriorAuthIsExpired() {
        Claim claim = buildClaim("SYN-5005", LocalDate.of(2026, 10, 15));
        Authorization auth = buildAuth("SYN-5005", "EXPIRED", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31));

        Optional<RuleFinding> finding = rule.evaluate(new ClaimEvaluationContext(claim, List.of(), List.of(auth), List.of()));

        assertTrue(finding.isPresent());
        assertEquals(MissingPriorAuthRule.RULE_CODE, finding.get().ruleCode());
    }

    private Claim buildClaim(String procedureCode, LocalDate serviceDate) {
        Claim c = new Claim();
        c.setId(1L);
        c.setPatientId(1L);
        c.setProcedureCode(procedureCode);
        c.setServiceDate(serviceDate);
        return c;
    }

    private Authorization buildAuth(String procedureCode, String status, LocalDate from, LocalDate to) {
        Authorization a = new Authorization();
        a.setPatientId(1L);
        a.setProcedureCode(procedureCode);
        a.setAuthNumber("AUTH-SYN-999");
        a.setStatus(status);
        a.setValidFrom(from);
        a.setValidTo(to);
        return a;
    }
}
