package com.conversationmarketplace.payouts.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PayoutListenerLockJpaRepository extends JpaRepository<PayoutListenerLockEntity, UUID> {
    @Modifying
    @Query(value = "INSERT INTO platform.payout_listener_locks (listener_id, updated_at) VALUES (:listenerId, :now) ON CONFLICT (listener_id) DO NOTHING", nativeQuery = true)
    void ensureLockRowExists(@Param("listenerId") UUID listenerId, @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM PayoutListenerLockEntity l WHERE l.listenerId = :listenerId")
    Optional<PayoutListenerLockEntity> findByIdForUpdate(@Param("listenerId") UUID listenerId);
}
