package com.conversationmarketplace.reporting.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BlockEventJpaRepository extends JpaRepository<BlockEventEntity, UUID> {
}
