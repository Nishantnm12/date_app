package com.conversationmarketplace.calling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SessionParticipantJpaRepository extends JpaRepository<SessionParticipantEntity, UUID> {
    List<SessionParticipantEntity> findBySessionId(UUID sessionId);

    Optional<SessionParticipantEntity> findBySessionIdAndUserId(UUID sessionId, UUID userId);
}
