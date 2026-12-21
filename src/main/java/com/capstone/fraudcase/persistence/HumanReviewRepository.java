package com.capstone.fraudcase.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface HumanReviewRepository extends JpaRepository<HumanReviewEntity, String> {
    List<HumanReviewEntity> findByCaseIdOrderByReviewedAtDesc(String caseId);
}
