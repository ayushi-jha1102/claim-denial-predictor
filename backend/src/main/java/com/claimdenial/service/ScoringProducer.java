package com.claimdenial.service;

import com.claimdenial.dto.ScoringRequestedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
public class ScoringProducer {

    private static final Logger log = LoggerFactory.getLogger(ScoringProducer.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String requestedTopic;
    private final boolean kafkaEnabled;

    public ScoringProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${app.kafka.requested-topic:claim.scoring.requested}") String requestedTopic,
            @Value("${app.kafka.enabled:true}") boolean kafkaEnabled
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.requestedTopic = requestedTopic;
        this.kafkaEnabled = kafkaEnabled;
    }

    public boolean publishScoringRequested(ScoringRequestedEvent event) {
        if (!kafkaEnabled) {
            log.info("Kafka disabled; skipping publish for eventId={}", event.eventId());
            return false;
        }
        try {
            String json = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(requestedTopic, String.valueOf(event.claimId()), json);
            log.info("Published {} for claimId={}, eventId={}", requestedTopic, event.claimId(), event.eventId());
            return true;
        } catch (Exception ex) {
            log.warn("Failed to publish {} for claimId={}: {}", requestedTopic, event.claimId(), ex.getMessage());
            return false;
        }
    }
}
