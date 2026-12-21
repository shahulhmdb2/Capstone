package com.capstone.fraudcase.domain;

import com.capstone.fraudcase.tools.ToolResults.*;

import java.util.List;
import java.util.Map;

/**
 * Aggregated observation set produced during the "act/observe" phase.
 * {@code toolResults} preserves each tool response by trace ID so the
 * recommendation can cite provenance.
 */
public record InvestigationEvidence(
        List<ToolExecution> executions,
        List<PolicyChunk> policyChunks) {

    /** A single recorded tool invocation. */
    public record ToolExecution(
            String traceId,
            String toolName,
            String status,          // OK | ERROR | NOT_FOUND
            long durationMs,
            Object result) {}

    public List<String> traceIds() {
        return executions.stream().map(ToolExecution::traceId).toList();
    }

    @SuppressWarnings("unchecked")
    public <T> T firstOfType(Class<T> type) {
        return executions.stream()
                .map(ToolExecution::result)
                .filter(type::isInstance)
                .map(type::cast)
                .findFirst()
                .orElse(null);
    }

    public List<TransactionDetails> transactionDetails() {
        return executions.stream()
                .map(ToolExecution::result)
                .filter(TransactionDetails.class::isInstance)
                .map(TransactionDetails.class::cast)
                .toList();
    }

    public Map<String, Object> asModelFacts() {
        return Map.of(
                "transactions", transactionDetails(),
                "customerRisk", firstOfType(CustomerRiskSignals.class),
                "deviceGeo", firstOfType(DeviceGeoSignals.class),
                "merchantRisk", executions.stream()
                        .map(ToolExecution::result).filter(MerchantRiskSignals.class::isInstance)
                        .map(MerchantRiskSignals.class::cast).toList(),
                "priorDisputes", firstOfType(PriorDisputes.class),
                "sla", firstOfType(SlaEstimate.class),
                "policyChunks", policyChunks);
    }
}
