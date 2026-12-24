package com.conversationmarketplace.ledger.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SessionSettlementJpaRepository extends JpaRepository<SessionSettlementEntity, UUID> {
    Optional<SessionSettlementEntity> findBySessionId(UUID sessionId);
}
