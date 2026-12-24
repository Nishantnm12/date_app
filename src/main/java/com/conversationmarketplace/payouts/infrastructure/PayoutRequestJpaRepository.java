package com.conversationmarketplace.payouts.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayoutRequestJpaRepository extends JpaRepository<PayoutRequestEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PayoutRequestEntity p WHERE p.id = :id")
    Optional<PayoutRequestEntity> findByIdForUpdate(@Param("id") UUID id);

    Optional<PayoutRequestEntity> findByListenerIdAndIdempotencyKey(UUID listenerId, String idempotencyKey);

    Optional<PayoutRequestEntity> findByIdAndListenerId(UUID id, UUID listenerId);

    List<PayoutRequestEntity> findByListenerIdOrderByCreatedAtDescIdDesc(UUID listenerId, Pageable pageable);

    List<PayoutRequestEntity> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    List<PayoutRequestEntity> findByProviderAndCreatedAtBetweenOrderByCreatedAtAsc(
            String provider, Instant periodStart, Instant periodEnd);
}
