package com.conversationmarketplace.calling.infrastructure;

import com.conversationmarketplace.calling.contracts.CallSessionState;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SessionJpaRepository extends JpaRepository<SessionEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from SessionEntity s where s.id = :id")
    Optional<SessionEntity> findByIdForUpdate(UUID id);

    Optional<SessionEntity> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);

    @Query("select s from SessionEntity s where s.customerId = :userId or s.listenerId = :userId order by s.requestedAt desc, s.id desc")
    Page<SessionEntity> findForParticipant(UUID userId, Pageable pageable);

    @Query("select s from SessionEntity s where s.state = :state and s.ringDeadline <= :now")
    List<SessionEntity> findExpiredRinging(CallSessionState state, Instant now);

    @Query("select s from SessionEntity s where s.state = :state and s.connectDeadline <= :now")
    List<SessionEntity> findExpiredConnecting(CallSessionState state, Instant now);

    @Query("select s from SessionEntity s where s.state = :state and s.reconnectDeadline <= :now")
    List<SessionEntity> findExpiredReconnecting(CallSessionState state, Instant now);
}
