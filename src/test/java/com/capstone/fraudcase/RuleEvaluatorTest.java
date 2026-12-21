package com.capstone.fraudcase;

import com.capstone.fraudcase.agent.RuleEvaluator;
import com.capstone.fraudcase.agent.RuleEvaluator.FactsDigest;
import com.capstone.fraudcase.agent.RuleEvaluator.RuleOutcome;
import com.capstone.fraudcase.domain.FraudCaseContext.ClaimFacts;
import com.capstone.fraudcase.domain.FraudCaseContext.TransactionFact;
import com.capstone.fraudcase.domain.Enums.*;
import com.capstone.fraudcase.tools.ToolResults.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Deterministic rule tests — one per required fallback rule. */
class RuleEvaluatorTest {

    private FactsDigest base() {
        ClaimFacts claim = new ClaimFacts(false, true, ClaimedIssue.UNAUTHORISED,
                ContactOutcome.REACHED, null);
        TransactionFact intake = new TransactionFact("TXN-1", Instant.now(),
                new BigDecimal("100"), Currency.USD, "MRC-X",
                TransactionChannel.ECOMMERCE, TransactionStatus.POSTED);
        TransactionDetails td = new TransactionDetails(true, "TXN-1",
                TransactionStatus.POSTED, TransactionChannel.ECOMMERCE, Instant.now(),
                new BigDecimal("100"), "USD", "MRC****X", "NONE", "fp-1", List.of());
        return new FactsDigest("CASE-T", Channel.WEB, "CUST-T", AccountAgeBand.OVER_1_YEAR,
                "stmt", claim, List.of(intake), List.of(td),
                List.of(), null, List.of(), null, true,
                List.of(new PolicyChunk("doc.md", "sec", "c-1", 0.9, "text")));
    }

    @Test
    void multiSourceAnomalyRoutesToFraudInvestigation() {
        FactsDigest d = new FactsDigest("CASE-T", Channel.WEB, "CUST-T",
                AccountAgeBand.OVER_1_YEAR, "stmt",
                base().claim(), base().intakeTransactions(), base().transactionDetails(),
                List.of(new Signal("NEW_PAYEE_PATTERN", "x", Severity.HIGH, "mock")),
                new DeviceGeoSignals(true, true, 4000, 30, Severity.HIGH, 0.9, false, "mock"),
                List.of(new MerchantRiskSignals("MRC-X", "DIGITAL", "HIGH", List.of(), "mock")),
                null, true, base().policyChunks());
        RuleOutcome o = RuleEvaluator.evaluate(d);
        assertEquals(Classification.UNAUTHORISED_TRANSACTION, o.classification());
        assertEquals(RecommendedRoute.FRAUD_INVESTIGATION, o.route());
        assertEquals(RiskLevel.HIGH, o.riskLevel());
        assertTrue(o.rulesFired().contains(RuleEvaluator.R_FRAUD));
        assertFalse(o.evidenceSummary().isEmpty());
    }

    @Test
    void recognisedMerchantWithDeliveryIssueRoutesToMerchantDispute() {
        FactsDigest b = base();
        ClaimFacts claim = new ClaimFacts(true, true, ClaimedIssue.NON_DELIVERY,
                ContactOutcome.REACHED, null);
        FactsDigest d = new FactsDigest(b.caseId(), b.channel(), b.customerRef(),
                b.accountAgeBand(), b.statement(), claim, b.intakeTransactions(),
                b.transactionDetails(), b.customerAnomalies(), b.deviceGeo(),
                b.merchantRisk(), b.priorDisputes(), true, b.policyChunks());
        RuleOutcome o = RuleEvaluator.evaluate(d);
        assertEquals(Classification.MERCHANT_OR_BILLING_DISPUTE, o.classification());
        assertEquals(RecommendedRoute.MERCHANT_DISPUTE, o.route());
        assertTrue(o.rulesFired().contains(RuleEvaluator.R_MERCHANT));
    }

    @Test
    void duplicateFingerprintRoutesToPaymentOperations() {
        FactsDigest b = base();
        TransactionDetails t2 = new TransactionDetails(true, "TXN-2",
                TransactionStatus.POSTED, TransactionChannel.ECOMMERCE, Instant.now(),
                new BigDecimal("100"), "USD", "MRC****X", "NONE", "fp-1", List.of());
        TransactionFact intake2 = new TransactionFact("TXN-2", Instant.now(),
                new BigDecimal("100"), Currency.USD, "MRC-X",
                TransactionChannel.ECOMMERCE, TransactionStatus.POSTED);
        FactsDigest d = new FactsDigest(b.caseId(), b.channel(), b.customerRef(),
                b.accountAgeBand(), b.statement(), b.claim(),
                List.of(b.intakeTransactions().get(0), intake2),
                List.of(b.transactionDetails().get(0), t2),
                b.customerAnomalies(), b.deviceGeo(), b.merchantRisk(),
                b.priorDisputes(), true, b.policyChunks());
        RuleOutcome o = RuleEvaluator.evaluate(d);
        assertEquals(Classification.DUPLICATE_OR_PROCESSING_ERROR, o.classification());
        assertEquals(RecommendedRoute.PAYMENT_OPERATIONS, o.route());
        assertTrue(o.rulesFired().contains(RuleEvaluator.R_DUPLICATE));
    }

    @Test
    void missingTransactionEvidenceYieldsInsufficientEvidence() {
        FactsDigest b = base();
        TransactionDetails missing = new TransactionDetails(false, "TXN-X", null,
                TransactionChannel.ECOMMERCE, Instant.now(), new BigDecimal("10"),
                "USD", "MRC**", null, null, List.of());
        FactsDigest d = new FactsDigest(b.caseId(), b.channel(), b.customerRef(),
                b.accountAgeBand(), b.statement(), b.claim(), b.intakeTransactions(),
                List.of(missing), b.customerAnomalies(), b.deviceGeo(),
                b.merchantRisk(), b.priorDisputes(), true, b.policyChunks());
        RuleOutcome o = RuleEvaluator.evaluate(d);
        assertEquals(Classification.INSUFFICIENT_EVIDENCE, o.classification());
        assertEquals(RecommendedRoute.MANUAL_REVIEW, o.route());
        assertTrue(o.rulesFired().contains(RuleEvaluator.R_EVIDENCE_MISSING));
        assertFalse(o.missingInformation().isEmpty());
    }

    @Test
    void noPolicyContextForcesManualReview() {
        FactsDigest b = base();
        FactsDigest d = new FactsDigest(b.caseId(), b.channel(), b.customerRef(),
                b.accountAgeBand(), b.statement(), b.claim(), b.intakeTransactions(),
                b.transactionDetails(), b.customerAnomalies(), b.deviceGeo(),
                b.merchantRisk(), b.priorDisputes(), false, List.of());
        RuleOutcome o = RuleEvaluator.evaluate(d);
        assertEquals(RecommendedRoute.MANUAL_REVIEW, o.route());
        assertEquals(Classification.INSUFFICIENT_EVIDENCE, o.classification());
        assertTrue(o.rulesFired().contains(RuleEvaluator.R_NO_POLICY));
    }

    @Test
    void contradictorySignalsReduceConfidence() {
        FactsDigest b = base();
        FactsDigest d = new FactsDigest(b.caseId(), b.channel(), b.customerRef(),
                b.accountAgeBand(), b.statement(), b.claim(), b.intakeTransactions(),
                b.transactionDetails(),
                List.of(new Signal("NEW_PAYEE_PATTERN", "x", Severity.HIGH, "mock")),
                new DeviceGeoSignals(true, true, 3000, 20, Severity.HIGH, 0.8, true, "mock"),
                List.of(new MerchantRiskSignals("MRC-X", "G", "HIGH", List.of(), "mock")),
                null, true, b.policyChunks());
        RuleOutcome o = RuleEvaluator.evaluate(d);
        assertFalse(o.contradictions().isEmpty());
        assertTrue(o.confidence() <= 0.55);
    }
}
