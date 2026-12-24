package com.conversationmarketplace.training.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AssessmentQuestionJpaRepository extends JpaRepository<AssessmentQuestionEntity, UUID> {
    List<AssessmentQuestionEntity> findByAssessmentIdOrderByQuestionOrderAsc(UUID assessmentId);
}
