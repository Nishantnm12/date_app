package com.conversationmarketplace.catalog.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ConversationIntentJpaRepository extends JpaRepository<ConversationIntentEntity, UUID> {
    List<ConversationIntentEntity> findByActiveTrueOrderByCodeAsc();
}
