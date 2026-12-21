package com.capstone.fraudcase.domain;

import com.capstone.fraudcase.domain.Enums.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Immutable, validated snapshot of a dispute case handed to a
 * {@code FraudCaseProcessor}. Contains only masked/tokenised identifiers.
 */
public record FraudCaseContext(
        String caseId,
        Channel channel,
        Instant reportedAt,
        String statement,
        String customerRef,
        AccountAgeBand accountAgeBand,
        Boolean customerPresent,
        List<TransactionFact> transactions,
        ClaimFacts claim,
        boolean consentToInvestigate,
        Map<String, Object> attachmentsMetadata) {

    public record TransactionFact(
            String transactionId,
            Instant timestamp,
            BigDecimal amount,
            Currency currency,
            String merchant,
            TransactionChannel channel,
            TransactionStatus status) {}

    public record ClaimFacts(
            Boolean recognisesMerchant,
            Boolean cardPossession,
            ClaimedIssue claimedIssue,
            ContactOutcome contactOutcome,
            String note) {}

    public String transactionFingerprintSummary() {
        return transactions.stream()
                .map(t -> t.transactionId() + "|" + t.merchant() + "|" + t.amount() + "|" + t.channel())
                .reduce((a, b) -> a + "; " + b)
                .orElse("none");
    }
}
