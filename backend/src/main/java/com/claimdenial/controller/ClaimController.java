package com.claimdenial.controller;

import com.claimdenial.dto.ClaimRequest;
import com.claimdenial.dto.ClaimResponse;
import com.claimdenial.service.ClaimService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/claims")
public class ClaimController {

    private final ClaimService claimService;

    public ClaimController(ClaimService claimService) {
        this.claimService = claimService;
    }

    @GetMapping
    public List<ClaimResponse> listClaims() {
        return claimService.listClaims();
    }

    @GetMapping("/{id}")
    public ClaimResponse getClaim(@PathVariable Long id) {
        return claimService.getClaim(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClaimResponse createClaim(@Valid @RequestBody ClaimRequest request, Authentication auth) {
        return claimService.createClaim(request, auth.getName());
    }

    @PutMapping("/{id}")
    public ClaimResponse updateClaim(
            @PathVariable Long id,
            @Valid @RequestBody ClaimRequest request,
            Authentication auth
    ) {
        return claimService.updateClaim(id, request, auth.getName());
    }

    @PostMapping("/{id}/recheck")
    public ClaimResponse recheckClaim(@PathVariable Long id, Authentication auth) {
        return claimService.recheckClaim(id, auth.getName());
    }
}
