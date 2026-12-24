package com.conversationmarketplace.calling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface QualityFeedbackJpaRepository extends JpaRepository<QualityFeedbackEntity, UUID> {
    Optional<QualityFeedbackEntity> findBySessionIdAndAuthorId(UUID sessionId, UUID authorId);
}
