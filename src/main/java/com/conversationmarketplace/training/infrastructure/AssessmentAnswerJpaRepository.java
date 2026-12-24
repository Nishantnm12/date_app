package com.conversationmarketplace.training.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AssessmentAnswerJpaRepository extends JpaRepository<AssessmentAnswerEntity, AssessmentAnswerEntity.AnswerId> {
}
