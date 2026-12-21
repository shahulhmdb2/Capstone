package com.capstone.fraudcase.application;

import com.capstone.fraudcase.domain.Enums.ActorType;
import com.capstone.fraudcase.domain.Enums.AuditEventType;
import com.capstone.fraudcase.persistence.AuditEventEntity;
import com.capstone.fraudcase.persistence.AuditEventRepository;
import com.capstone.fraudcase.util.Hashing;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Append-only operational audit. Events are never updated or deleted.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditEventRepository repository;
    private final ObjectMapper objectMapper;

    public AuditService(AuditEventRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AuditEventEntity record(AuditEventType type, ActorType actor, String caseId, Object payload) {
        AuditEventEntity event = new AuditEventEntity();
        event.setEventId("evt-" + UUID.randomUUID());
        event.setCaseId(caseId);
        event.setEventType(type);
        event.setActorType(actor);
        event.setTimestamp(Instant.now());
        try {
            String json = payload == null ? "{}" : objectMapper.writeValueAsString(payload);
            event.setPayloadHash(Hashing.shortHash(json, 16));
            event.setDetail(json.length() > 2000 ? json.substring(0, 2000) : json);
        } catch (Exception e) {
            event.setPayloadHash("unserializable");
            event.setDetail(String.valueOf(payload));
        }
        AuditEventEntity saved = repository.save(event);
        log.debug("audit {} {} case={}", saved.getEventId(), type, caseId);
        return saved;
    }

    public AuditEventEntity record(AuditEventType type, String caseId, Object payload) {
        return record(type, ActorType.SYSTEM, caseId, payload);
    }

    @Transactional(readOnly = true)
    public List<AuditEventEntity> trail(String caseId) {
        return repository.findByCaseIdOrderByTimestamp(caseId);
    }
}
