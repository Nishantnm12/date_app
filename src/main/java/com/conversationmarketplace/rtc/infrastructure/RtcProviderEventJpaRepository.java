package com.conversationmarketplace.rtc.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RtcProviderEventJpaRepository extends JpaRepository<RtcProviderEventEntity, UUID> {
    Optional<RtcProviderEventEntity> findByProviderAndEventId(String provider, String eventId);
}
