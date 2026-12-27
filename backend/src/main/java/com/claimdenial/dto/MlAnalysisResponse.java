package com.claimdenial.dto;

import java.util.List;

public record MlAnalysisResponse(
        boolean available,
        String fallbackReason,
        Integer riskScore,
        Double probability,
        Double threshold,
        Boolean flagged,
        String riskLevel,
        List<ShapFactorDto> topShapFactors,
        List<PolicyCitationDto> policyCitations,
        String explanation,
        String explanationMode,
        String vectorStoreBackend,
        ModelMetricsDto modelMetrics
) {
    public record ShapFactorDto(
            String feature,
            String displayName,
            Double featureValue,
            Double shapValue,
            String direction
    ) {}

    public record PolicyCitationDto(
            String policyId,
            String title,
            String category,
            String content,
            Double similarity
    ) {}

    public record ModelMetricsDto(
            Double threshold,
            Double val_recall,
            Double val_precision,
            Double test_recall,
            Double test_precision,
            Integer test_size,
            Double test_positive_rate
    ) {}

    public static MlAnalysisResponse unavailable(String reason) {
        return new MlAnalysisResponse(
                false,
                reason,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                List.of(),
                null,
                "ML_UNAVAILABLE",
                null,
                null
        );
    }
}
