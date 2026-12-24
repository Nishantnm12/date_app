package com.conversationmarketplace.ledger.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface JournalJpaRepository extends JpaRepository<JournalEntity, UUID> {
    Optional<JournalEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<JournalEntity> findByReversalOf(UUID originalJournalId);
}
