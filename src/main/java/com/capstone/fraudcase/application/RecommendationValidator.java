package com.capstone.fraudcase.application;

import com.capstone.fraudcase.domain.FraudCaseRecommendation;
import com.capstone.fraudcase.domain.Enums.Classification;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Output-contract validation applied to every recommendation before it is
 * persisted or displayed, regardless of which processor produced it.
 */
@Component
public class RecommendationValidator {

    public List<String> validate(FraudCaseRecommendation r) {
        List<String> violations = new ArrayList<>();
        if (r == null) return List.of("recommendation is null");
        if (r.classification() == null) violations.add("classification is required");
        if (r.recommendedRoute() == null) violations.add("recommendedRoute is required");
        if (r.riskLevel() == null) violations.add("riskLevel is required");
        if (r.confidence() == null || r.confidence() < 0 || r.confidence() > 1)
            violations.add("confidence must be within [0,1]");
        if (!Boolean.TRUE.equals(r.humanReviewRequired()))
            violations.add("humanReviewRequired must be true for every recommendation");
        boolean noEvidence = r.evidenceSummary() == null || r.evidenceSummary().isEmpty();
        if (noEvidence && r.classification() != Classification.INSUFFICIENT_EVIDENCE)
            violations.add("at least one evidence item or an INSUFFICIENT_EVIDENCE outcome is required");
        if (r.rationale() == null || r.rationale().isBlank())
            violations.add("rationale is required");
        if (claimsPolicy(r) && (r.policyCitations() == null || r.policyCitations().isEmpty()))
            violations.add("policy source metadata is required when the rationale claims a policy requirement");
        return violations;
    }

    private boolean claimsPolicy(FraudCaseRecommendation r) {
        String text = (r.rationale() == null ? "" : r.rationale()).toLowerCase(Locale.ROOT);
        return text.contains("per policy") || text.contains("policy requires")
                || text.contains("procedure requires") || text.contains("required by policy")
                || text.contains("policy mandates") || text.contains("policy states")
                || text.contains("procedure specifies");
    }
}
