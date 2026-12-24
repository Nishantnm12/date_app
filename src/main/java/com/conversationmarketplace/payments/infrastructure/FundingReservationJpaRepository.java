package com.conversationmarketplace.payments.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface FundingReservationJpaRepository extends JpaRepository<FundingReservationEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from FundingReservationEntity f where f.sessionId = :sessionId")
    Optional<FundingReservationEntity> findBySessionIdForUpdate(UUID sessionId);

    Optional<FundingReservationEntity> findBySessionId(UUID sessionId);
}
