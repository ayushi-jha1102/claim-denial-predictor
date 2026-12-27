package com.claimdenial.rules;

import com.claimdenial.model.Authorization;
import com.claimdenial.model.Claim;
import com.claimdenial.model.Coverage;

import java.util.List;

public record ClaimEvaluationContext(
        Claim claim,
        List<Coverage> coverages,
        List<Authorization> authorizations,
        List<Claim> existingClaims
) {}
