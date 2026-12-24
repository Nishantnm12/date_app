package com.conversationmarketplace.training.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AssessmentJpaRepository extends JpaRepository<AssessmentEntity, UUID> {
    List<AssessmentEntity> findByModuleIdAndActiveTrue(UUID moduleId);

    List<AssessmentEntity> findByActiveTrue();
}
