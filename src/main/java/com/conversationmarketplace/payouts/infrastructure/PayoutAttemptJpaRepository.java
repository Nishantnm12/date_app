package com.conversationmarketplace.payouts.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayoutAttemptJpaRepository extends JpaRepository<PayoutAttemptEntity, UUID> {
    int countByPayoutId(UUID payoutId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM PayoutAttemptEntity a WHERE a.id = :id")
    Optional<PayoutAttemptEntity> findByIdForUpdate(@Param("id") UUID id);

    Optional<PayoutAttemptEntity> findFirstByPayoutIdOrderByAttemptNoDesc(UUID payoutId);

    Optional<PayoutAttemptEntity> findByProviderAndTransferRef(String provider, String transferRef);

    List<PayoutAttemptEntity> findByPayoutIdOrderByAttemptNoAsc(UUID payoutId);
}
