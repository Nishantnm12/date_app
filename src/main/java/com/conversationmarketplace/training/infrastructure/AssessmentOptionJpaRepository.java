package com.conversationmarketplace.training.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AssessmentOptionJpaRepository extends JpaRepository<AssessmentOptionEntity, UUID> {
    List<AssessmentOptionEntity> findByQuestionIdInOrderByOptionOrderAsc(Collection<UUID> questionIds);
}
