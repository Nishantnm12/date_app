package com.conversationmarketplace.payouts.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PayoutWebhookInboxJpaRepository extends JpaRepository<PayoutWebhookInboxEntity, UUID> {
    Optional<PayoutWebhookInboxEntity> findByProviderAndEventId(String provider, String eventId);
}
