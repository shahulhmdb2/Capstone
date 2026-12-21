package com.capstone.fraudcase.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TransactionClaimRepository extends JpaRepository<TransactionClaimEntity, String> {
    List<TransactionClaimEntity> findByCaseId(String caseId);
    boolean existsByCaseIdAndTransactionRef(String caseId, String transactionRef);
}
