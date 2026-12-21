package com.capstone.fraudcase.persistence;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "tool_trace", indexes = @Index(columnList = "caseId"))
public class ToolTraceEntity {

    @Id
    private String traceId;

    @Column(nullable = false)
    private String caseId;

    @Column(nullable = false)
    private String toolName;

    private String requestHash;

    @Column(nullable = false)
    private String status;      // OK | ERROR | NOT_FOUND

    private long durationMs;

    @Lob
    private String resultSummary;

    @Column(nullable = false)
    private Instant createdAt;

    public String getTraceId() { return traceId; }
    public void setTraceId(String v) { this.traceId = v; }
    public String getCaseId() { return caseId; }
    public void setCaseId(String v) { this.caseId = v; }
    public String getToolName() { return toolName; }
    public void setToolName(String v) { this.toolName = v; }
    public String getRequestHash() { return requestHash; }
    public void setRequestHash(String v) { this.requestHash = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public long getDurationMs() { return durationMs; }
    public void setDurationMs(long v) { this.durationMs = v; }
    public String getResultSummary() { return resultSummary; }
    public void setResultSummary(String v) { this.resultSummary = v; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant v) { this.createdAt = v; }
}
