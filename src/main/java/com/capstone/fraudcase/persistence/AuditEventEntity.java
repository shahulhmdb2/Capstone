package com.capstone.fraudcase.persistence;

import com.capstone.fraudcase.domain.Enums.ActorType;
import com.capstone.fraudcase.domain.Enums.AuditEventType;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * Append-only audit trail. No update/delete paths are exposed.
 */
@Entity
@Table(name = "audit_event", indexes = @Index(columnList = "caseId,timestamp"))
public class AuditEventEntity {

    @Id
    private String eventId;

    private String caseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AuditEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ActorType actorType;

    @Column(nullable = false)
    private Instant timestamp;

    private String payloadHash;

    @Lob
    private String detail;

    public String getEventId() { return eventId; }
    public void setEventId(String v) { this.eventId = v; }
    public String getCaseId() { return caseId; }
    public void setCaseId(String v) { this.caseId = v; }
    public AuditEventType getEventType() { return eventType; }
    public void setEventType(AuditEventType v) { this.eventType = v; }
    public ActorType getActorType() { return actorType; }
    public void setActorType(ActorType v) { this.actorType = v; }
    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant v) { this.timestamp = v; }
    public String getPayloadHash() { return payloadHash; }
    public void setPayloadHash(String v) { this.payloadHash = v; }
    public String getDetail() { return detail; }
    public void setDetail(String v) { this.detail = v; }
}
