package com.conversationmarketplace.payouts.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayoutHoldJpaRepository extends JpaRepository<PayoutHoldEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM PayoutHoldEntity h WHERE h.id = :id")
    Optional<PayoutHoldEntity> findByIdForUpdate(@Param("id") UUID id);

    List<PayoutHoldEntity> findByListenerIdAndActiveTrue(UUID listenerId);
}
