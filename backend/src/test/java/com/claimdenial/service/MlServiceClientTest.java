package com.claimdenial.service;

import com.claimdenial.dto.MlAnalysisResponse;
import com.claimdenial.dto.MlScoreRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MlServiceClientTest {

    @Test
    void returnsUnavailableFallbackWhenDisabled() {
        MlServiceClient client = new MlServiceClient("http://localhost:8001", false);
        MlScoreRequest request = new MlScoreRequest(
                "SYN-2002", "SDX-I20", 45000, "AETH-GOLD-01",
                42, true, 300, true, false, 5, 2, 0.08, 1, false
        );

        MlAnalysisResponse response = client.scoreClaim(request);

        assertFalse(response.available());
        assertEquals("ML_UNAVAILABLE", response.explanationMode());
        assertNotNull(response.fallbackReason());
        assertTrue(response.topShapFactors().isEmpty());
        assertTrue(response.policyCitations().isEmpty());
    }

    @Test
    void returnsUnavailableFallbackWhenServiceUnreachable() {
        MlServiceClient client = new MlServiceClient("http://localhost:59999", true);
        MlScoreRequest request = new MlScoreRequest(
                "SYN-2002", "SDX-I20", 45000, "AETH-GOLD-01",
                42, true, 300, true, false, 5, 2, 0.08, 1, true
        );

        MlAnalysisResponse response = client.scoreClaim(request);

        assertFalse(response.available());
        assertEquals("ML_UNAVAILABLE", response.explanationMode());
        assertNotNull(response.fallbackReason());
        assertTrue(response.fallbackReason().contains("ML service unreachable"));
    }
}
