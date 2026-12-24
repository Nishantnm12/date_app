package com.conversationmarketplace.presence.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AvailabilitySlotJpaRepository extends JpaRepository<AvailabilitySlotEntity, UUID> {
    List<AvailabilitySlotEntity> findByListenerIdOrderByStartsAtAsc(UUID listenerId);

    Optional<AvailabilitySlotEntity> findByIdAndListenerId(UUID id, UUID listenerId);
}
