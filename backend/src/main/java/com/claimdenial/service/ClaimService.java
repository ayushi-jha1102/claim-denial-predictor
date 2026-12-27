package com.claimdenial.service;

import com.claimdenial.dto.CheckHistoryResponse;
import com.claimdenial.dto.ClaimRequest;
import com.claimdenial.dto.ClaimResponse;
import com.claimdenial.dto.MlAnalysisResponse;
import com.claimdenial.dto.MlScoreRequest;
import com.claimdenial.dto.ScoringRequestedEvent;
import com.claimdenial.model.Authorization;
import com.claimdenial.model.CheckHistory;
import com.claimdenial.model.Claim;
import com.claimdenial.model.Coverage;
import com.claimdenial.model.Patient;
import com.claimdenial.repository.AuthorizationRepository;
import com.claimdenial.repository.CheckHistoryRepository;
import com.claimdenial.repository.ClaimRepository;
import com.claimdenial.repository.CoverageRepository;
import com.claimdenial.repository.PatientRepository;
import com.claimdenial.rules.ClaimEvaluationContext;
import com.claimdenial.rules.ClaimRuleEngine;
import com.claimdenial.rules.RuleFinding;
import com.claimdenial.rules.SyntheticCodeCatalog;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ClaimService {

    private final ClaimRepository claimRepository;
    private final PatientRepository patientRepository;
    private final CoverageRepository coverageRepository;
    private final AuthorizationRepository authorizationRepository;
    private final CheckHistoryRepository checkHistoryRepository;
    private final ClaimRuleEngine ruleEngine;
    private final ScoringProducer scoringProducer;
    private final ObjectMapper objectMapper;

    public ClaimService(
            ClaimRepository claimRepository,
            PatientRepository patientRepository,
            CoverageRepository coverageRepository,
            AuthorizationRepository authorizationRepository,
            CheckHistoryRepository checkHistoryRepository,
            ClaimRuleEngine ruleEngine,
            ScoringProducer scoringProducer,
            ObjectMapper objectMapper
    ) {
        this.claimRepository = claimRepository;
        this.patientRepository = patientRepository;
        this.coverageRepository = coverageRepository;
        this.authorizationRepository = authorizationRepository;
        this.checkHistoryRepository = checkHistoryRepository;
        this.ruleEngine = ruleEngine;
        this.scoringProducer = scoringProducer;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<ClaimResponse> listClaims() {
        List<Claim> claims = claimRepository.findAllByOrderByUpdatedAtDesc();
        Map<Long, Patient> patientsById = patientRepository.findAll().stream()
                .collect(Collectors.toMap(Patient::getId, Function.identity()));
        return claims.stream()
                .map(c -> toResponse(c, patientsById.get(c.getPatientId()), List.of(), deserializeMlAnalysis(c.getMlAnalysisJson()), List.of()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ClaimResponse getClaim(Long id) {
        Claim claim = findClaimOrThrow(id);
        Patient patient = findPatientOrThrow(claim.getPatientId());
        List<CheckHistoryResponse> history = loadHistory(claim.getId());
        List<RuleFinding> latestFindings = history.isEmpty() ? List.of() : history.get(0).findings();
        MlAnalysisResponse mlAnalysis = deserializeMlAnalysis(claim.getMlAnalysisJson());
        if (mlAnalysis == null && !history.isEmpty()) {
            mlAnalysis = history.get(0).mlAnalysis();
        }
        return toResponse(claim, patient, latestFindings, mlAnalysis, history);
    }

    @Transactional
    public ClaimResponse createClaim(ClaimRequest request, String username) {
        Patient patient = findPatientOrThrow(request.patientId());
        Claim claim = new Claim();
        claim.setClaimNumber("CLM-SYN-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        applyRequest(claim, request);
        claim.setStatus("DRAFT");
        claim.setCreatedAt(OffsetDateTime.now());
        claim.setUpdatedAt(OffsetDateTime.now());

        Claim saved = claimRepository.save(claim);
        return evaluateAndRecord(saved, patient, username);
    }

    @Transactional
    public ClaimResponse updateClaim(Long id, ClaimRequest request, String username) {
        Claim claim = findClaimOrThrow(id);
        Patient patient = findPatientOrThrow(request.patientId());
        applyRequest(claim, request);
        claim.setUpdatedAt(OffsetDateTime.now());
        Claim saved = claimRepository.save(claim);
        return evaluateAndRecord(saved, patient, username);
    }

    @Transactional
    public ClaimResponse recheckClaim(Long id, String username) {
        Claim claim = findClaimOrThrow(id);
        Patient patient = findPatientOrThrow(claim.getPatientId());
        claim.setUpdatedAt(OffsetDateTime.now());
        return evaluateAndRecord(claim, patient, username);
    }

    private ClaimResponse evaluateAndRecord(Claim claim, Patient patient, String username) {
        List<Coverage> coverages = coverageRepository.findByPatientId(claim.getPatientId());
        List<Authorization> authorizations = authorizationRepository
                .findByPatientIdAndProcedureCode(claim.getPatientId(), claim.getProcedureCode());
        List<Claim> existingClaims = claimRepository.findByPatientIdAndProcedureCodeAndServiceDate(
                claim.getPatientId(), claim.getProcedureCode(), claim.getServiceDate());

        ClaimEvaluationContext context = new ClaimEvaluationContext(claim, coverages, authorizations, existingClaims);
        ClaimRuleEngine.EvaluationResult result = ruleEngine.evaluate(context);

        String eventId = UUID.randomUUID().toString();
        claim.setLatestScore(result.riskScore());
        claim.setLatestRiskLevel(result.riskLevel());
        claim.setStatus(result.passed() ? "READY" : "NEEDS_REVIEW");
        claim.setScoringStatus("PENDING");
        claim.setLatestScoringEventId(eventId);
        claim.setMlAnalysisJson(null);
        claim.setUpdatedAt(OffsetDateTime.now());
        Claim updatedClaim = claimRepository.save(claim);

        CheckHistory history = new CheckHistory();
        history.setClaimId(updatedClaim.getId());
        history.setCheckedAt(OffsetDateTime.now());
        history.setRiskScore(result.riskScore());
        history.setRiskLevel(result.riskLevel());
        history.setPassed(result.passed());
        history.setFindingsJson(serializeFindings(result.findings()));
        history.setScoringStatus("PENDING");
        history.setScoringEventId(eventId);
        history.setMlAnalysisJson(null);
        history.setCheckedBy(username);
        CheckHistory savedHistory = checkHistoryRepository.save(history);

        MlScoreRequest mlRequest = buildMlScoreRequest(updatedClaim, patient, coverages, authorizations, existingClaims, !result.passed());
        boolean published = scoringProducer.publishScoringRequested(
                new ScoringRequestedEvent(eventId, updatedClaim.getId(), savedHistory.getId(), mlRequest)
        );

        MlAnalysisResponse initialMlAnalysis = null;
        if (!published) {
            initialMlAnalysis = MlAnalysisResponse.unavailable("Kafka scoring broker unavailable; showing Phase 1 rules only.");
            String fallbackJson = serializeMlAnalysis(initialMlAnalysis);
            updatedClaim.setScoringStatus("FAILED");
            updatedClaim.setMlAnalysisJson(fallbackJson);
            updatedClaim = claimRepository.save(updatedClaim);

            savedHistory.setScoringStatus("FAILED");
            savedHistory.setMlAnalysisJson(fallbackJson);
            checkHistoryRepository.save(savedHistory);
        }

        List<CheckHistoryResponse> fullHistory = loadHistory(updatedClaim.getId());
        return toResponse(updatedClaim, patient, result.findings(), initialMlAnalysis, fullHistory);
    }

    private MlScoreRequest buildMlScoreRequest(
            Claim claim,
            Patient patient,
            List<Coverage> coverages,
            List<Authorization> authorizations,
            List<Claim> existingClaims,
            boolean ruleFlagged
    ) {
        LocalDate serviceDate = claim.getServiceDate();
        int ageYears = (int) Math.max(0, ChronoUnit.YEARS.between(patient.getDob(), serviceDate));

        Coverage activeCoverage = coverages.stream()
                .filter(c -> SyntheticCodeCatalog.INSURER_NAME.equalsIgnoreCase(c.getInsurerName())
                        && "ACTIVE".equalsIgnoreCase(c.getStatus())
                        && !serviceDate.isBefore(c.getEffectiveFrom())
                        && (c.getEffectiveTo() == null || !serviceDate.isAfter(c.getEffectiveTo())))
                .findFirst()
                .orElse(null);

        boolean coverageActive = activeCoverage != null;
        String planCode = activeCoverage != null
                ? activeCoverage.getPlanCode()
                : (coverages.isEmpty() ? "AETH-GOLD-01" : coverages.get(0).getPlanCode());
        int tenureDays = activeCoverage != null
                ? (int) Math.max(0, ChronoUnit.DAYS.between(activeCoverage.getEffectiveFrom(), serviceDate))
                : 0;

        boolean priorAuthValid = !SyntheticCodeCatalog.requiresPriorAuth(claim.getProcedureCode())
                || authorizations.stream().anyMatch(a ->
                "APPROVED".equalsIgnoreCase(a.getStatus())
                        && !serviceDate.isBefore(a.getValidFrom())
                        && !serviceDate.isAfter(a.getValidTo()));

        boolean isDuplicate = existingClaims.stream()
                .anyMatch(other -> !other.getId().equals(claim.getId())
                        && claim.getProviderNpi().equalsIgnoreCase(other.getProviderNpi()));

        int submissionLagDays = (int) Math.max(0, ChronoUnit.DAYS.between(serviceDate, LocalDate.now()));
        int serviceDayOfWeek = serviceDate.getDayOfWeek().getValue() - 1;
        double providerDenialRate = claim.getProviderNpi().endsWith("2222") ? 0.24 : 0.08;
        int recentClaimCount = Math.max(1, existingClaims.size());

        return new MlScoreRequest(
                claim.getProcedureCode(),
                claim.getDiagnosisCode(),
                claim.getAmountCents(),
                planCode,
                ageYears,
                coverageActive,
                tenureDays,
                priorAuthValid,
                isDuplicate,
                submissionLagDays,
                serviceDayOfWeek,
                providerDenialRate,
                recentClaimCount,
                ruleFlagged
        );
    }

    private void applyRequest(Claim claim, ClaimRequest request) {
        claim.setPatientId(request.patientId());
        claim.setProcedureCode(request.procedureCode().trim().toUpperCase());
        claim.setDiagnosisCode(request.diagnosisCode().trim().toUpperCase());
        claim.setServiceDate(request.serviceDate());
        claim.setAmountCents(request.amountCents());
        claim.setProviderNpi(request.providerNpi().trim().toUpperCase());
    }

    private List<CheckHistoryResponse> loadHistory(Long claimId) {
        return checkHistoryRepository.findByClaimIdOrderByCheckedAtDesc(claimId).stream()
                .map(h -> new CheckHistoryResponse(
                        h.getId(),
                        h.getCheckedAt(),
                        h.getRiskScore(),
                        h.getRiskLevel(),
                        h.getPassed(),
                        deserializeFindings(h.getFindingsJson()),
                        h.getScoringStatus(),
                        deserializeMlAnalysis(h.getMlAnalysisJson()),
                        h.getCheckedBy()
                ))
                .toList();
    }

    private ClaimResponse toResponse(
            Claim claim,
            Patient patient,
            List<RuleFinding> latestFindings,
            MlAnalysisResponse mlAnalysis,
            List<CheckHistoryResponse> history
    ) {
        return new ClaimResponse(
                claim.getId(),
                claim.getClaimNumber(),
                claim.getPatientId(),
                patient != null ? patient.getFullName() : "Unknown",
                patient != null ? patient.getMemberId() : "",
                claim.getProcedureCode(),
                claim.getDiagnosisCode(),
                claim.getServiceDate(),
                claim.getAmountCents(),
                claim.getProviderNpi(),
                claim.getStatus(),
                claim.getLatestScore(),
                claim.getLatestRiskLevel(),
                claim.getCreatedAt(),
                claim.getUpdatedAt(),
                latestFindings,
                claim.getScoringStatus(),
                mlAnalysis,
                history
        );
    }

    private String serializeMlAnalysis(MlAnalysisResponse mlAnalysis) {
        if (mlAnalysis == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(mlAnalysis);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private MlAnalysisResponse deserializeMlAnalysis(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, MlAnalysisResponse.class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private String serializeFindings(List<RuleFinding> findings) {
        try {
            return objectMapper.writeValueAsString(findings);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize rule findings", e);
        }
    }

    private List<RuleFinding> deserializeFindings(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (JsonProcessingException e) {
            return Collections.emptyList();
        }
    }

    private Claim findClaimOrThrow(Long id) {
        return claimRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Claim not found: " + id));
    }

    private Patient findPatientOrThrow(Long id) {
        return patientRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found: " + id));
    }
}
