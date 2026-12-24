package com.conversationmarketplace.payments.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface InboxEventJpaRepository extends JpaRepository<InboxEventEntity, UUID> {
    Optional<InboxEventEntity> findByProviderAndEventId(String provider, String eventId);
}
