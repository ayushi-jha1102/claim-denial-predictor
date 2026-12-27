package com.claimdenial.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

public record ClaimRequest(
        @NotNull Long patientId,
        @NotBlank String procedureCode,
        @NotBlank String diagnosisCode,
        @NotNull LocalDate serviceDate,
        @NotNull @Positive Integer amountCents,
        @NotBlank String providerNpi
) {}
