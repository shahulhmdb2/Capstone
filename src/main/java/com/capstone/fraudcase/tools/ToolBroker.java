package com.capstone.fraudcase.tools;

import com.capstone.fraudcase.domain.InvestigationEvidence.ToolExecution;
import com.capstone.fraudcase.domain.Enums.ActorType;
import com.capstone.fraudcase.domain.Enums.AuditEventType;
import com.capstone.fraudcase.application.AuditService;
import com.capstone.fraudcase.persistence.ToolTraceRepository;
import com.capstone.fraudcase.persistence.ToolTraceEntity;
import com.capstone.fraudcase.tools.ToolResults.TransactionDetails;
import com.capstone.fraudcase.util.Hashing;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Single allow-listed entry point for evidence tools. Wraps every call with a
 * persisted {@link ToolTraceEntity} (request hash, status, duration, result
 * summary) so tool usage is observable and reproducible.
 */
@Component
public class ToolBroker {

    private static final Logger log = LoggerFactory.getLogger(ToolBroker.class);
    private static final AtomicLong SEQ = new AtomicLong(100);

    private final ToolTraceRepository traceRepository;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public ToolBroker(ToolTraceRepository traceRepository, AuditService auditService,
                      ObjectMapper objectMapper) {
        this.traceRepository = traceRepository;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    public <T> ToolExecution call(String caseId, String toolName, Object request, Supplier<T> fn) {
        String traceId = "tool-" + SEQ.incrementAndGet();
        String requestHash = Hashing.shortHash(toJson(request), 12);
        long started = System.nanoTime();
        T result = null;
        String status = "OK";
        String error = null;
        try {
            result = fn.get();
            if (result instanceof TransactionDetails td && !td.found()) {
                status = "NOT_FOUND";
            }
        } catch (Exception e) {
            status = "ERROR";
            error = e.getMessage();
            log.warn("tool {} failed for case {}: {}", toolName, caseId, e.getMessage());
        }
        long durationMs = (System.nanoTime() - started) / 1_000_000;

        ToolTraceEntity trace = new ToolTraceEntity();
        trace.setTraceId(traceId);
        trace.setCaseId(caseId);
        trace.setToolName(toolName);
        trace.setRequestHash(requestHash);
        trace.setStatus(status);
        trace.setDurationMs(durationMs);
        trace.setResultSummary(summarise(result, error));
        trace.setCreatedAt(Instant.now());
        traceRepository.save(trace);

        auditService.record(AuditEventType.TOOL_CALLED, ActorType.AGENT, caseId,
                Map.of("traceId", traceId, "tool", toolName, "status", status));

        return new ToolExecution(traceId, toolName, status, durationMs,
                status.equals("ERROR") ? Map.of("error", String.valueOf(error)) : result);
    }

    private String summarise(Object result, String error) {
        if (error != null) return "error: " + error;
        if (result == null) return "null";
        String json = toJson(result);
        return json.length() > 500 ? json.substring(0, 500) : json;
    }

    private String toJson(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }
}
