package com.conversationmarketplace.training.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TrainingCompletionJpaRepository extends JpaRepository<TrainingCompletionEntity, UUID> {
    List<TrainingCompletionEntity> findByApplicationId(UUID applicationId);

    Optional<TrainingCompletionEntity> findByApplicationIdAndModuleId(UUID applicationId, UUID moduleId);
}
