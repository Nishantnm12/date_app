package com.conversationmarketplace.rtc.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RtcRoomJpaRepository extends JpaRepository<RtcRoomEntity, UUID> {
    Optional<RtcRoomEntity> findBySessionId(UUID sessionId);

    Optional<RtcRoomEntity> findByProviderAndProviderRoomId(String provider, String providerRoomId);
}
