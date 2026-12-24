package com.conversationmarketplace.catalog.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ConversationTagJpaRepository extends JpaRepository<ConversationTagEntity, UUID> {
    List<ConversationTagEntity> findByActiveTrueOrderByCodeAsc();
}
