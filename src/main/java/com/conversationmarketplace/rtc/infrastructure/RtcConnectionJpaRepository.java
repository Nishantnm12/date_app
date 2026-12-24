package com.conversationmarketplace.rtc.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RtcConnectionJpaRepository extends JpaRepository<RtcConnectionEntity, UUID> {
    Optional<RtcConnectionEntity> findByRoomIdAndUserIdAndConnectionEpoch(UUID roomId, UUID userId, long connectionEpoch);
}
