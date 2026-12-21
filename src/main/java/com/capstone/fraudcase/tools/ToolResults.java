package com.capstone.fraudcase.tools;

import com.capstone.fraudcase.domain.Enums.Severity;
import com.capstone.fraudcase.domain.Enums.TransactionChannel;
import com.capstone.fraudcase.domain.Enums.TransactionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Structured tool responses. All data is synthetic and deterministic. */
public final class ToolResults {

    private ToolResults() {}

    public record Signal(String code, String description, Severity severity, String provenance) {}

    public record TransactionDetails(
            boolean found,
            String transactionId,
            TransactionStatus status,
            TransactionChannel channel,
            Instant timestamp,
            BigDecimal amount,
            String currency,
            String maskedMerchant,
            String authenticationOutcome,   // e.g. NONE, CHALLENGED_PASSED, CHALLENGED_FAILED
            String fingerprint,             // stable hash of merchant|amount|card-band|hour
            List<String> timeline) {}

    public record CustomerRiskSignals(
            String customerRef,
            String accountAgeBand,
            List<Signal> anomalies,
            String provenance) {}

    public record DeviceGeoSignals(
            boolean newDevice,
            boolean impossibleTravel,
            double distanceKm,
            long timeDeltaMinutes,
            Severity anomalySeverity,
            double confidence,
            boolean contradictsKnownPattern,
            String provenance) {}

    public record MerchantRiskSignals(
            String merchant,
            String category,
            String priorDisputeRateBand,    // LOW | MEDIUM | HIGH
            List<String> riskFlags,
            String provenance) {}

    public record PriorDisputes(
            int last30Days,
            int last90Days,
            int last365Days,
            String outcomesSummary,
            String provenance) {}

    public record SlaEstimate(
            String queue,
            int targetHours,
            Instant targetBy,
            String explanation) {}

    public record PolicyChunk(
            String source,
            String section,
            String chunkId,
            Double score,
            String text) {}

    public record PolicyEvidence(List<PolicyChunk> chunks, String provenance) {}
}
