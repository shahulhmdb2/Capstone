package com.capstone.fraudcase.persistence;

import com.capstone.fraudcase.domain.Enums.*;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "recommendation", indexes = @Index(columnList = "caseId"))
public class RecommendationEntity {

    @Id
    private String recommendationId;

    @Column(nullable = false)
    private String caseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProcessingMode mode;

    @Enumerated(EnumType.STRING)
    private Classification classification;

    @Enumerated(EnumType.STRING)
    private RecommendedRoute route;

    @Enumerated(EnumType.STRING)
    private RiskLevel risk;

    private Double confidence;

    @Column(nullable = false)
    private boolean humanReviewRequired;

    @Lob
    private String rationale;

    @Lob
    private String evidenceSummaryJson;

    @Lob
    private String missingInfoJson;

    @Lob
    private String rulesFiredJson;

    @Lob
    private String toolTraceIdsJson;

    @Lob
    private String contradictionsJson;

    @Lob
    private String planJson;

    @Lob
    private String rawModelResponse;

    @Column(nullable = false)
    private Instant createdAt;

    private String modelVersion;
    private String promptVersion;

    public String getRecommendationId() { return recommendationId; }
    public void setRecommendationId(String v) { this.recommendationId = v; }
    public String getCaseId() { return caseId; }
    public void setCaseId(String v) { this.caseId = v; }
    public ProcessingMode getMode() { return mode; }
    public void setMode(ProcessingMode v) { this.mode = v; }
    public Classification getClassification() { return classification; }
    public void setClassification(Classification v) { this.classification = v; }
    public RecommendedRoute getRoute() { return route; }
    public void setRoute(RecommendedRoute v) { this.route = v; }
    public RiskLevel getRisk() { return risk; }
    public void setRisk(RiskLevel v) { this.risk = v; }
    public Double getConfidence() { return confidence; }
    public void setConfidence(Double v) { this.confidence = v; }
    public boolean isHumanReviewRequired() { return humanReviewRequired; }
    public void setHumanReviewRequired(boolean v) { this.humanReviewRequired = v; }
    public String getRationale() { return rationale; }
    public void setRationale(String v) { this.rationale = v; }
    public String getEvidenceSummaryJson() { return evidenceSummaryJson; }
    public void setEvidenceSummaryJson(String v) { this.evidenceSummaryJson = v; }
    public String getMissingInfoJson() { return missingInfoJson; }
    public void setMissingInfoJson(String v) { this.missingInfoJson = v; }
    public String getRulesFiredJson() { return rulesFiredJson; }
    public void setRulesFiredJson(String v) { this.rulesFiredJson = v; }
    public String getToolTraceIdsJson() { return toolTraceIdsJson; }
    public void setToolTraceIdsJson(String v) { this.toolTraceIdsJson = v; }
    public String getContradictionsJson() { return contradictionsJson; }
    public void setContradictionsJson(String v) { this.contradictionsJson = v; }
    public String getPlanJson() { return planJson; }
    public void setPlanJson(String v) { this.planJson = v; }
    public String getRawModelResponse() { return rawModelResponse; }
    public void setRawModelResponse(String v) { this.rawModelResponse = v; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant v) { this.createdAt = v; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String v) { this.modelVersion = v; }
    public String getPromptVersion() { return promptVersion; }
    public void setPromptVersion(String v) { this.promptVersion = v; }
}
