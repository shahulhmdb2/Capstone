package com.capstone.fraudcase.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AuditEventRepository extends JpaRepository<AuditEventEntity, String> {
    List<AuditEventEntity> findByCaseIdOrderByTimestamp(String caseId);
}
