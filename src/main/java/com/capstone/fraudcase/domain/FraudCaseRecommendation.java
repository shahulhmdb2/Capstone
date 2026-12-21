package com.capstone.fraudcase.domain;

import com.capstone.fraudcase.domain.Enums.*;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Structured output contract produced by a FraudCaseProcessor.
 * Advisory only — the human reviewer owns the final disposition.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FraudCaseRecommendation(
        String caseId,
        Classification classification,
        RiskLevel riskLevel,
        RecommendedRoute recommendedRoute,
        Double confidence,
        Boolean humanReviewRequired,
        List<String> evidenceSummary,
        List<PolicyCitation> policyCitations,
        List<String> missingInformation,
        List<String> rulesFired,
        List<String> toolTraceIds,
        String rationale,
        ProcessingMode mode,
        List<String> contradictions,
        List<String> plan) {

    public record PolicyCitation(String source, String section, String chunkId, Double score) {}
}
