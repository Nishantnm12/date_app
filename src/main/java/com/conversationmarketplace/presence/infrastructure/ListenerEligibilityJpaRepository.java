package com.conversationmarketplace.presence.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ListenerEligibilityJpaRepository extends JpaRepository<ListenerEligibilityEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from ListenerEligibilityEntity e where e.listenerId = :listenerId")
    Optional<ListenerEligibilityEntity> findByIdForUpdate(UUID listenerId);

    List<ListenerEligibilityEntity> findByListenerIdInAndAvailableIntentTrue(Collection<UUID> listenerIds);
}
