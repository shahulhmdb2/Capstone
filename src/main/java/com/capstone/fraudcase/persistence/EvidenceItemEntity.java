package com.capstone.fraudcase.persistence;

import com.capstone.fraudcase.domain.Enums.EvidenceType;
import com.capstone.fraudcase.domain.Enums.Severity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "evidence_item", indexes = @Index(columnList = "caseId"))
public class EvidenceItemEntity {

    @Id
    private String evidenceId;

    @Column(nullable = false)
    private String caseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EvidenceType type;

    private String code;

    @Lob
    @Column(name = "evidence_value")
    private String value;

    @Enumerated(EnumType.STRING)
    private Severity severity;

    private String source;

    private String traceId;

    @Column(nullable = false)
    private Instant observedAt;

    public String getEvidenceId() { return evidenceId; }
    public void setEvidenceId(String v) { this.evidenceId = v; }
    public String getCaseId() { return caseId; }
    public void setCaseId(String v) { this.caseId = v; }
    public EvidenceType getType() { return type; }
    public void setType(EvidenceType v) { this.type = v; }
    public String getCode() { return code; }
    public void setCode(String v) { this.code = v; }
    public String getValue() { return value; }
    public void setValue(String v) { this.value = v; }
    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity v) { this.severity = v; }
    public String getSource() { return source; }
    public void setSource(String v) { this.source = v; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String v) { this.traceId = v; }
    public Instant getObservedAt() { return observedAt; }
    public void setObservedAt(Instant v) { this.observedAt = v; }
}
