package com.claimdenial.rules;

import com.claimdenial.model.Claim;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DuplicateClaimRuleTest {

    private final DuplicateClaimRule rule = new DuplicateClaimRule();

    @Test
    void passesWhenOnlySelfExistsDuringRecheck() {
        Claim current = buildClaim(10L, "CLM-SYN-0010");
        Claim sameRecordInDb = buildClaim(10L, "CLM-SYN-0010");

        Optional<RuleFinding> finding = rule.evaluate(new ClaimEvaluationContext(current, List.of(), List.of(), List.of(sameRecordInDb)));

        assertTrue(finding.isEmpty());
    }

    @Test
    void flagsWhenAnotherClaimMatchesPatientProcedureDateAndProvider() {
        Claim current = buildClaim(11L, "CLM-SYN-0011");
        Claim existing = buildClaim(10L, "CLM-SYN-0010");

        Optional<RuleFinding> finding = rule.evaluate(new ClaimEvaluationContext(current, List.of(), List.of(), List.of(existing)));

        assertTrue(finding.isPresent());
        assertEquals(DuplicateClaimRule.RULE_CODE, finding.get().ruleCode());
        assertEquals("Duplicate Claim", finding.get().denialReason());
    }

    private Claim buildClaim(Long id, String claimNumber) {
        Claim c = new Claim();
        c.setId(id);
        c.setClaimNumber(claimNumber);
        c.setPatientId(1L);
        c.setProcedureCode("SYN-2002");
        c.setServiceDate(LocalDate.of(2026, 10, 15));
        c.setProviderNpi("NPI-SYN-1111");
        return c;
    }
}
