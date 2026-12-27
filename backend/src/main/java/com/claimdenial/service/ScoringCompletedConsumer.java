package com.claimdenial.service;

import com.claimdenial.dto.MlAnalysisResponse;
import com.claimdenial.dto.ScoringCompletedEvent;
import com.claimdenial.model.CheckHistory;
import com.claimdenial.model.Claim;
import com.claimdenial.model.ProcessedEvent;
import com.claimdenial.repository.CheckHistoryRepository;
import com.claimdenial.repository.ClaimRepository;
import com.claimdenial.repository.ProcessedEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

@Service
public class ScoringCompletedConsumer {

    private static final Logger log = LoggerFactory.getLogger(ScoringCompletedConsumer.class);

    private final ClaimRepository claimRepository;
    private final CheckHistoryRepository checkHistoryRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final ObjectMapper objectMapper;
    private final String completedTopic;

    public ScoringCompletedConsumer(
            ClaimRepository claimRepository,
            CheckHistoryRepository checkHistoryRepository,
            ProcessedEventRepository processedEventRepository,
            ObjectMapper objectMapper,
            @Value("${app.kafka.completed-topic:claim.scoring.completed}") String completedTopic
    ) {
        this.claimRepository = claimRepository;
        this.checkHistoryRepository = checkHistoryRepository;
        this.processedEventRepository = processedEventRepository;
        this.objectMapper = objectMapper;
        this.completedTopic = completedTopic;
    }

    @KafkaListener(
            topics = "${app.kafka.completed-topic:claim.scoring.completed}",
            groupId = "${spring.kafka.consumer.group-id:claim-denial-backend}",
            autoStartup = "${app.kafka.enabled:true}"
    )
    @Transactional
    public void onScoringCompleted(String rawMessage) {
        ScoringCompletedEvent event;
        try {
            event = objectMapper.readValue(rawMessage, ScoringCompletedEvent.class);
        } catch (Exception ex) {
            log.error("Failed to deserialize {} message: {}", completedTopic, ex.getMessage());
            return;
        }

        if (event.eventId() == null || event.claimId() == null) {
            log.warn("Ignoring malformed {} event without eventId or claimId", completedTopic);
            return;
        }

        // Idempotency guard: skip duplicate deliveries
        if (processedEventRepository.existsById(event.eventId())) {
            log.info("Duplicate {} event ignored: eventId={}", completedTopic, event.eventId());
            return;
        }

        MlAnalysisResponse mlAnalysis = event.mlAnalysis() != null
                ? event.mlAnalysis()
                : MlAnalysisResponse.unavailable("Empty ML payload in Kafka event");
        String status = mlAnalysis.available() ? "COMPLETED" : "FAILED";
        String mlJson;
        try {
            mlJson = objectMapper.writeValueAsString(mlAnalysis);
        } catch (Exception ex) {
            mlJson = null;
            status = "FAILED";
        }

        final String finalMlJson = mlJson;
        final String finalStatus = status;

        Claim claim = claimRepository.findById(event.claimId()).orElse(null);
        if (claim != null) {
            claim.setMlAnalysisJson(finalMlJson);
            claim.setScoringStatus(finalStatus);
            claim.setLatestScoringEventId(event.eventId());
            claim.setUpdatedAt(OffsetDateTime.now());
            claimRepository.save(claim);
        }

        if (event.checkHistoryId() != null) {
            CheckHistory history = checkHistoryRepository.findById(event.checkHistoryId()).orElse(null);
            if (history != null) {
                history.setMlAnalysisJson(finalMlJson);
                history.setScoringStatus(finalStatus);
                history.setScoringEventId(event.eventId());
                checkHistoryRepository.save(history);
            }
        }

        processedEventRepository.save(new ProcessedEvent(event.eventId(), completedTopic));
        log.info("Persisted {} result for claimId={}, eventId={}, status={}",
                completedTopic, event.claimId(), event.eventId(), finalStatus);
    }
}
