package com.claimdenial.service;

import com.claimdenial.dto.MlAnalysisResponse;
import com.claimdenial.dto.MlScoreRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class MlServiceClient {

    private static final Logger log = LoggerFactory.getLogger(MlServiceClient.class);

    private final RestClient restClient;
    private final boolean enabled;

    public MlServiceClient(
            @Value("${app.ml-service.url:http://localhost:8001}") String baseUrl,
            @Value("${app.ml-service.enabled:true}") boolean enabled
    ) {
        this.enabled = enabled;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(3000);
        requestFactory.setReadTimeout(10000);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    public MlAnalysisResponse scoreClaim(MlScoreRequest request) {
        if (!enabled) {
            return MlAnalysisResponse.unavailable("ML service integration is disabled");
        }
        try {
            MlAnalysisResponse response = restClient.post()
                    .uri("/score")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(MlAnalysisResponse.class);
            if (response == null) {
                return MlAnalysisResponse.unavailable("ML service returned an empty response");
            }
            return response;
        } catch (Exception ex) {
            log.warn("ML service call failed; returning rule-only fallback: {}", ex.getMessage());
            return MlAnalysisResponse.unavailable("ML service unreachable: " + ex.getMessage());
        }
    }
}
