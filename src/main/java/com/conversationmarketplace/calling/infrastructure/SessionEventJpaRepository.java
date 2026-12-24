package com.conversationmarketplace.calling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SessionEventJpaRepository extends JpaRepository<SessionEventEntity, UUID> {
    List<SessionEventEntity> findBySessionIdOrderBySequenceAsc(UUID sessionId);

    int countBySessionId(UUID sessionId);
}
