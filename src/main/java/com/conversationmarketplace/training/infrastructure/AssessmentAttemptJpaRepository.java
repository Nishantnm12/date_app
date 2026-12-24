package com.conversationmarketplace.training.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssessmentAttemptJpaRepository extends JpaRepository<AssessmentAttemptEntity, UUID> {
    List<AssessmentAttemptEntity> findByApplicationIdAndAssessmentIdOrderByAttemptNumberAsc(UUID applicationId, UUID assessmentId);

    List<AssessmentAttemptEntity> findByApplicationId(UUID applicationId);

    Optional<AssessmentAttemptEntity> findByIdAndUserId(UUID id, UUID userId);
}
