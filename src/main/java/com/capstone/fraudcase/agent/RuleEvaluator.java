package com.capstone.fraudcase.agent;

import com.capstone.fraudcase.domain.FraudCaseContext;
import com.capstone.fraudcase.domain.FraudCaseContext.ClaimFacts;
import com.capstone.fraudcase.domain.FraudCaseContext.TransactionFact;
import com.capstone.fraudcase.domain.FraudCaseRecommendation.PolicyCitation;
import com.capstone.fraudcase.domain.InvestigationEvidence;
import com.capstone.fraudcase.domain.Enums.*;
import com.capstone.fraudcase.tools.ToolResults.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Deterministic decision core. Evaluates configured fallback rules over a
 * serializable {@link FactsDigest} of intake facts plus tool evidence.
 * The same digest is embedded in the LLM prompt so the model grounds its
 * recommendation on identical, auditable facts.
 */
public final class RuleEvaluator {

    private RuleEvaluator() {}

    public static final String R_EVIDENCE_MISSING = "R01-EVIDENCE-MISSING";
    public static final String R_DUPLICATE = "R02-DUPLICATE-FINGERPRINT";
    public static final String R_FRAUD = "R03-MULTI-SOURCE-ANOMALY";
    public static final String R_MERCHANT = "R04-RECOGNISED-MERCHANT-DISPUTE";
    public static final String R_NO_POLICY = "R05-NO-POLICY-CONTEXT";
    public static final String R_CUSTOMER_QUERY = "R06-CUSTOMER-QUERY";
    public static final String R_DEFAULT = "R07-DEFAULT-MANUAL-REVIEW";

    /** Plain-data, JSON-serialisable bundle of every fact the decision needs. */
    public record FactsDigest(
            String caseId,
            Channel channel,
            String customerRef,
            AccountAgeBand accountAgeBand,
            String statement,
            ClaimFacts claim,
            List<TransactionFact> intakeTransactions,
            List<TransactionDetails> transactionDetails,
            List<Signal> customerAnomalies,
            DeviceGeoSignals deviceGeo,
            List<MerchantRiskSignals> merchantRisk,
            PriorDisputes priorDisputes,
            boolean policyFound,
            List<PolicyChunk> policyChunks) {

        public static FactsDigest from(FraudCaseContext ctx, InvestigationEvidence ev) {
            CustomerRiskSignals crs = ev.firstOfType(CustomerRiskSignals.class);
            List<MerchantRiskSignals> merchants = ev.executions().stream()
                    .map(InvestigationEvidence.ToolExecution::result)
                    .filter(MerchantRiskSignals.class::isInstance)
                    .map(MerchantRiskSignals.class::cast).toList();
            return new FactsDigest(
                    ctx.caseId(), ctx.channel(), ctx.customerRef(), ctx.accountAgeBand(),
                    ctx.statement(), ctx.claim(), ctx.transactions(),
                    ev.transactionDetails(),
                    crs == null ? List.of() : crs.anomalies(),
                    ev.firstOfType(DeviceGeoSignals.class),
                    merchants,
                    ev.firstOfType(PriorDisputes.class),
                    !ev.policyChunks().isEmpty(),
                    ev.policyChunks());
        }
    }

    public record RuleOutcome(
            Classification classification,
            RiskLevel riskLevel,
            RecommendedRoute route,
            double confidence,
            List<String> evidenceSummary,
            List<String> missingInformation,
            List<String> contradictions,
            List<String> rulesFired,
            List<String> plan,
            String rationale) {}

    public static RuleOutcome evaluate(FactsDigest d) {
        List<String> rules = new ArrayList<>();
        List<String> evidence = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        List<String> contradictions = new ArrayList<>();

        List<TransactionDetails> txns = d.transactionDetails() == null
                ? List.of() : d.transactionDetails();
        List<TransactionDetails> found = txns.stream().filter(TransactionDetails::found).toList();
        DeviceGeoSignals deviceGeo = d.deviceGeo();
        PriorDisputes priors = d.priorDisputes();
        List<MerchantRiskSignals> merchants = d.merchantRisk() == null
                ? List.of() : d.merchantRisk();
        List<Signal> anomalies = d.customerAnomalies() == null
                ? List.of() : d.customerAnomalies();
        ClaimedIssue issue = d.claim() != null ? d.claim().claimedIssue() : null;
        Boolean recognises = d.claim() != null ? d.claim().recognisesMerchant() : null;
        Boolean cardInHand = d.claim() != null ? d.claim().cardPossession() : null;

        // ---- observable evidence summary ----------------------------------
        if (Boolean.FALSE.equals(recognises))
            evidence.add("customer denies recognising merchant");
        if (Boolean.TRUE.equals(cardInHand))
            evidence.add("card still in customer possession");
        for (TransactionDetails t : found) {
            evidence.add("transaction %s %s %s %s (%s)".formatted(
                    t.transactionId(), t.amount(), t.currency(), t.channel(), t.status()));
            if ("NONE".equals(t.authenticationOutcome())
                    && t.channel() == TransactionChannel.ECOMMERCE) {
                missing.add("authentication challenge outcome for " + t.transactionId());
            }
        }
        for (Signal a : anomalies) {
            evidence.add(a.code().toLowerCase().replace('_', ' ') + " (" + a.severity() + ")");
        }
        if (deviceGeo != null) {
            if (deviceGeo.newDevice()) evidence.add("new device");
            if (deviceGeo.impossibleTravel())
                evidence.add("geo anomaly %.0fkm in %dmin".formatted(
                        deviceGeo.distanceKm(), deviceGeo.timeDeltaMinutes()));
        }
        for (MerchantRiskSignals m : merchants) {
            evidence.add("merchant %s dispute-rate band %s".formatted(
                    m.merchant(), m.priorDisputeRateBand()));
        }
        if (priors != null && priors.last365Days() > 0)
            evidence.add(priors.last365Days() + " prior disputes in 365d");

        // ---- contradictions -------------------------------------------------
        if (deviceGeo != null && deviceGeo.contradictsKnownPattern())
            contradictions.add("device/geo signals contradict the customer's known pattern");
        if (Boolean.TRUE.equals(recognises)
                && anomalies.stream().anyMatch(a -> a.severity() == Severity.HIGH))
            contradictions.add("customer recognises merchant but behavioural signals show high-risk anomalies");
        if (issue == ClaimedIssue.UNAUTHORISED && Boolean.TRUE.equals(recognises))
            contradictions.add("claim is UNAUTHORISED yet customer recognises the merchant");

        // ---- duplicate fingerprint ------------------------------------------
        Map<String, Long> fingerprintCounts = found.stream()
                .map(TransactionDetails::fingerprint).filter(Objects::nonNull)
                .collect(Collectors.groupingBy(f -> f, Collectors.counting()));
        String duplicateFp = fingerprintCounts.entrySet().stream()
                .filter(e -> e.getValue() > 1).map(Map.Entry::getKey).findFirst().orElse(null);
        if (duplicateFp == null && d.intakeTransactions() != null
                && d.intakeTransactions().size() > 1) {
            Map<String, Long> pairs = d.intakeTransactions().stream()
                    .collect(Collectors.groupingBy(
                            t -> t.merchant() + "|" + t.amount(), Collectors.counting()));
            if (pairs.values().stream().anyMatch(c -> c > 1)) duplicateFp = "intake-pair";
        }

        // ---- missing required evidence ---------------------------------------
        boolean txnMissing = d.intakeTransactions() == null || d.intakeTransactions().isEmpty()
                || txns.size() < d.intakeTransactions().size()
                || txns.stream().anyMatch(t -> !t.found());
        if (txnMissing) missing.add("transaction detail unavailable for lookup");
        if (deviceGeo == null) missing.add("device/geo signals unavailable");
        if (!d.policyFound()) missing.add("no policy passage above similarity threshold");

        // ---- rule evaluation --------------------------------------------------
        long highSources = countHighSeveritySources(anomalies, deviceGeo, merchants);
        Classification classification;
        RecommendedRoute route;
        RiskLevel risk;
        double confidence;
        String rationale;

        if (txnMissing) {
            rules.add(R_EVIDENCE_MISSING);
            classification = Classification.INSUFFICIENT_EVIDENCE;
            route = RecommendedRoute.MANUAL_REVIEW;
            risk = RiskLevel.MEDIUM;
            confidence = 0.9;
            rationale = "Required transaction evidence could not be retrieved; escalating for manual evidence collection.";
        } else if (duplicateFp != null) {
            rules.add(R_DUPLICATE);
            classification = Classification.DUPLICATE_OR_PROCESSING_ERROR;
            route = RecommendedRoute.PAYMENT_OPERATIONS;
            risk = RiskLevel.MEDIUM;
            confidence = 0.88;
            evidence.add("duplicate transaction fingerprint " + duplicateFp);
            rationale = "Identical transaction fingerprints detected; probable duplicate processing.";
        } else if (Boolean.FALSE.equals(recognises) && highSources >= 2) {
            rules.add(R_FRAUD);
            classification = Classification.UNAUTHORISED_TRANSACTION;
            route = RecommendedRoute.FRAUD_INVESTIGATION;
            risk = RiskLevel.HIGH;
            confidence = Math.min(0.95, 0.65 + 0.1 * highSources);
            rationale = "Customer denies the merchant and multiple independent high-severity signals support unauthorised use.";
        } else if (Boolean.TRUE.equals(recognises) && isMerchantDisputeIssue(issue)) {
            rules.add(R_MERCHANT);
            classification = Classification.MERCHANT_OR_BILLING_DISPUTE;
            route = RecommendedRoute.MERCHANT_DISPUTE;
            risk = RiskLevel.MEDIUM;
            confidence = 0.8;
            rationale = "Merchant is recognised; the dispute concerns fulfilment, cancellation or billing.";
        } else if (issue == ClaimedIssue.OTHER && !Boolean.FALSE.equals(recognises)) {
            rules.add(R_CUSTOMER_QUERY);
            classification = Classification.CUSTOMER_QUERY;
            route = RecommendedRoute.SERVICE_RESOLUTION;
            risk = RiskLevel.LOW;
            confidence = 0.75;
            rationale = "No loss claim detected; customer seeks transaction information.";
        } else {
            rules.add(R_DEFAULT);
            classification = Classification.INSUFFICIENT_EVIDENCE;
            route = RecommendedRoute.MANUAL_REVIEW;
            risk = RiskLevel.MEDIUM;
            confidence = 0.6;
            rationale = "Evidence does not meet any routing rule; escalating for manual review.";
        }

        // ---- policy grounding guardrail ---------------------------------------
        if (!d.policyFound()) {
            rules.add(R_NO_POLICY);
            route = RecommendedRoute.MANUAL_REVIEW;
            classification = Classification.INSUFFICIENT_EVIDENCE;
            rationale += " No policy passage met the similarity threshold, so no procedure is asserted.";
        }

        // ---- contradiction penalty ---------------------------------------------
        if (!contradictions.isEmpty()) {
            confidence = Math.min(confidence, 0.55);
            if (contradictions.size() >= 2) {
                route = RecommendedRoute.MANUAL_REVIEW;
                classification = Classification.INSUFFICIENT_EVIDENCE;
            }
        }

        List<String> plan = List.of(
                "validate intake and mask identifiers",
                "collect transaction, customer, device/geo, merchant and prior-dispute evidence",
                "retrieve applicable policy passages",
                "classify dispute, assess risk and recommend route",
                "persist recommendation for human review");

        return new RuleOutcome(classification, risk, route,
                Math.round(confidence * 100.0) / 100.0,
                List.copyOf(evidence), List.copyOf(missing), List.copyOf(contradictions),
                List.copyOf(rules), plan, rationale);
    }

    public static List<PolicyCitation> citationsOf(List<PolicyChunk> chunks) {
        if (chunks == null) return List.of();
        return chunks.stream()
                .map(c -> new PolicyCitation(c.source(), c.section(), c.chunkId(), c.score()))
                .toList();
    }

    private static long countHighSeveritySources(List<Signal> anomalies,
                                                 DeviceGeoSignals dgs,
                                                 List<MerchantRiskSignals> merchants) {
        long n = 0;
        if (anomalies.stream().anyMatch(a -> a.severity() == Severity.HIGH)) n++;
        if (dgs != null && dgs.anomalySeverity() == Severity.HIGH) n++;
        if (merchants.stream().anyMatch(m -> "HIGH".equals(m.priorDisputeRateBand()))) n++;
        return n;
    }

    private static boolean isMerchantDisputeIssue(ClaimedIssue issue) {
        return issue == ClaimedIssue.NON_DELIVERY
                || issue == ClaimedIssue.CANCELLED_RECURRING
                || issue == ClaimedIssue.AMOUNT_DISPUTE
                || issue == ClaimedIssue.CREDIT_NOT_PROCESSED;
    }
}
