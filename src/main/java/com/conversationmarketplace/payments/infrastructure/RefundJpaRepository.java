package com.conversationmarketplace.payments.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefundJpaRepository extends JpaRepository<RefundEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RefundEntity r WHERE r.id = :id")
    Optional<RefundEntity> findByIdForUpdate(@Param("id") UUID id);

    Optional<RefundEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<RefundEntity> findByProviderAndProviderRefundRef(String provider, String providerRefundRef);

    List<RefundEntity> findByPaymentId(UUID paymentId);

    List<RefundEntity> findByProviderAndCreatedAtBetweenOrderByCreatedAtAsc(
            String provider, Instant periodStart, Instant periodEnd);
}
