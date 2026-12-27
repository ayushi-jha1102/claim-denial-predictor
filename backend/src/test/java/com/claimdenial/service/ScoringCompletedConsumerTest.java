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
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ScoringCompletedConsumerTest {

    @Test
    void ignoresDuplicateCompletedEventsIdempotently() throws Exception {
        ClaimRepository claimRepo = Mockito.mock(ClaimRepository.class);
        CheckHistoryRepository historyRepo = Mockito.mock(CheckHistoryRepository.class);
        ProcessedEventRepository processedRepo = Mockito.mock(ProcessedEventRepository.class);
        ObjectMapper mapper = new ObjectMapper();

        ScoringCompletedConsumer consumer = new ScoringCompletedConsumer(
                claimRepo, historyRepo, processedRepo, mapper, "claim.scoring.completed"
        );

        when(processedRepo.existsById("evt-123")).thenReturn(true);

        String payload = mapper.writeValueAsString(new ScoringCompletedEvent(
                "evt-123", 1L, 2L, MlAnalysisResponse.unavailable("test")
        ));
        consumer.onScoringCompleted(payload);

        verify(claimRepo, never()).save(any());
        verify(historyRepo, never()).save(any());
        verify(processedRepo, never()).save(any());
    }

    @Test
    void persistsCompletedResultAndRecordsProcessedEvent() throws Exception {
        ClaimRepository claimRepo = Mockito.mock(ClaimRepository.class);
        CheckHistoryRepository historyRepo = Mockito.mock(CheckHistoryRepository.class);
        ProcessedEventRepository processedRepo = Mockito.mock(ProcessedEventRepository.class);
        ObjectMapper mapper = new ObjectMapper();

        ScoringCompletedConsumer consumer = new ScoringCompletedConsumer(
                claimRepo, historyRepo, processedRepo, mapper, "claim.scoring.completed"
        );

        Claim claim = new Claim();
        claim.setId(1L);
        claim.setScoringStatus("PENDING");

        CheckHistory history = new CheckHistory();
        history.setId(2L);
        history.setScoringStatus("PENDING");

        when(processedRepo.existsById("evt-456")).thenReturn(false);
        when(claimRepo.findById(1L)).thenReturn(Optional.of(claim));
        when(historyRepo.findById(2L)).thenReturn(Optional.of(history));

        MlAnalysisResponse ml = new MlAnalysisResponse(
                true, null, 72, 0.72, 0.45, true, "HIGH",
                List.of(), List.of(), "Mock explanation", "MOCK", "in_memory", null
        );
        String payload = mapper.writeValueAsString(new ScoringCompletedEvent("evt-456", 1L, 2L, ml));
        consumer.onScoringCompleted(payload);

        assertEquals("COMPLETED", claim.getScoringStatus());
        assertEquals("evt-456", claim.getLatestScoringEventId());
        assertEquals("COMPLETED", history.getScoringStatus());
        verify(claimRepo).save(claim);
        verify(historyRepo).save(history);
        verify(processedRepo).save(any(ProcessedEvent.class));
    }
}
