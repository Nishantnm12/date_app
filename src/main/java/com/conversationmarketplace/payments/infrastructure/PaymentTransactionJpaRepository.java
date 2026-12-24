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

public interface PaymentTransactionJpaRepository extends JpaRepository<PaymentTransactionEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PaymentTransactionEntity p WHERE p.id = :id")
    Optional<PaymentTransactionEntity> findByIdForUpdate(@Param("id") UUID id);

    Optional<PaymentTransactionEntity> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);

    Optional<PaymentTransactionEntity> findByIdAndUserId(UUID id, UUID userId);

    Optional<PaymentTransactionEntity> findByProviderAndProviderPaymentRef(String provider, String providerPaymentRef);

    List<PaymentTransactionEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<PaymentTransactionEntity> findByProviderAndCreatedAtBetweenOrderByCreatedAtAsc(
            String provider, Instant periodStart, Instant periodEnd);
}
