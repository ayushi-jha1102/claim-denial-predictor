package com.claimdenial.model;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "check_history")
public class CheckHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "claim_id", nullable = false)
    private Long claimId;

    @Column(name = "checked_at", nullable = false)
    private OffsetDateTime checkedAt = OffsetDateTime.now();

    @Column(name = "risk_score", nullable = false)
    private Integer riskScore;

    @Column(name = "risk_level", nullable = false, length = 16)
    private String riskLevel;

    @Column(nullable = false)
    private Boolean passed;

    @Column(name = "findings_json", nullable = false, columnDefinition = "TEXT")
    private String findingsJson;

    @Column(name = "ml_analysis_json", columnDefinition = "TEXT")
    private String mlAnalysisJson;

    @Column(name = "scoring_status", nullable = false, length = 24)
    private String scoringStatus = "COMPLETED";

    @Column(name = "scoring_event_id", length = 128)
    private String scoringEventId;

    @Column(name = "checked_by", nullable = false, length = 64)
    private String checkedBy;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getClaimId() { return claimId; }
    public void setClaimId(Long claimId) { this.claimId = claimId; }
    public OffsetDateTime getCheckedAt() { return checkedAt; }
    public void setCheckedAt(OffsetDateTime checkedAt) { this.checkedAt = checkedAt; }
    public Integer getRiskScore() { return riskScore; }
    public void setRiskScore(Integer riskScore) { this.riskScore = riskScore; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public Boolean getPassed() { return passed; }
    public void setPassed(Boolean passed) { this.passed = passed; }
    public String getFindingsJson() { return findingsJson; }
    public void setFindingsJson(String findingsJson) { this.findingsJson = findingsJson; }
    public String getMlAnalysisJson() { return mlAnalysisJson; }
    public void setMlAnalysisJson(String mlAnalysisJson) { this.mlAnalysisJson = mlAnalysisJson; }
    public String getScoringStatus() { return scoringStatus; }
    public void setScoringStatus(String scoringStatus) { this.scoringStatus = scoringStatus; }
    public String getScoringEventId() { return scoringEventId; }
    public void setScoringEventId(String scoringEventId) { this.scoringEventId = scoringEventId; }
    public String getCheckedBy() { return checkedBy; }
    public void setCheckedBy(String checkedBy) { this.checkedBy = checkedBy; }
}
