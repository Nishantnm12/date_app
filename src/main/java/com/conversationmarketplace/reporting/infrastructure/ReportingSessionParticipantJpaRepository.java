package com.conversationmarketplace.reporting.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ReportingSessionParticipantJpaRepository
        extends JpaRepository<ReportingSessionParticipantEntity, ReportingSessionParticipantEntity.ParticipantKey> {
    boolean existsByIdSessionIdAndIdUserId(UUID sessionId, UUID userId);
}
