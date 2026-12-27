package com.claimdenial.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "claims")
public class Claim {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "claim_number", nullable = false, unique = true, length = 64)
    private String claimNumber;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Column(name = "procedure_code", nullable = false, length = 32)
    private String procedureCode;

    @Column(name = "diagnosis_code", nullable = false, length = 32)
    private String diagnosisCode;

    @Column(name = "service_date", nullable = false)
    private LocalDate serviceDate;

    @Column(name = "amount_cents", nullable = false)
    private Integer amountCents;

    @Column(name = "provider_npi", nullable = false, length = 32)
    private String providerNpi;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "latest_score", nullable = false)
    private Integer latestScore = 0;

    @Column(name = "latest_risk_level", nullable = false, length = 16)
    private String latestRiskLevel = "LOW";

    @Column(name = "ml_analysis_json", columnDefinition = "TEXT")
    private String mlAnalysisJson;

    @Column(name = "scoring_status", nullable = false, length = 24)
    private String scoringStatus = "COMPLETED";

    @Column(name = "latest_scoring_event_id", length = 128)
    private String latestScoringEventId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getClaimNumber() { return claimNumber; }
    public void setClaimNumber(String claimNumber) { this.claimNumber = claimNumber; }
    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }
    public String getProcedureCode() { return procedureCode; }
    public void setProcedureCode(String procedureCode) { this.procedureCode = procedureCode; }
    public String getDiagnosisCode() { return diagnosisCode; }
    public void setDiagnosisCode(String diagnosisCode) { this.diagnosisCode = diagnosisCode; }
    public LocalDate getServiceDate() { return serviceDate; }
    public void setServiceDate(LocalDate serviceDate) { this.serviceDate = serviceDate; }
    public Integer getAmountCents() { return amountCents; }
    public void setAmountCents(Integer amountCents) { this.amountCents = amountCents; }
    public String getProviderNpi() { return providerNpi; }
    public void setProviderNpi(String providerNpi) { this.providerNpi = providerNpi; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getLatestScore() { return latestScore; }
    public void setLatestScore(Integer latestScore) { this.latestScore = latestScore; }
    public String getLatestRiskLevel() { return latestRiskLevel; }
    public void setLatestRiskLevel(String latestRiskLevel) { this.latestRiskLevel = latestRiskLevel; }
    public String getMlAnalysisJson() { return mlAnalysisJson; }
    public void setMlAnalysisJson(String mlAnalysisJson) { this.mlAnalysisJson = mlAnalysisJson; }
    public String getScoringStatus() { return scoringStatus; }
    public void setScoringStatus(String scoringStatus) { this.scoringStatus = scoringStatus; }
    public String getLatestScoringEventId() { return latestScoringEventId; }
    public void setLatestScoringEventId(String latestScoringEventId) { this.latestScoringEventId = latestScoringEventId; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
