package com.conversationmarketplace.earnings.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EarningAllocationJpaRepository extends JpaRepository<EarningAllocationEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM EarningAllocationEntity a WHERE a.earningId = :earningId")
    Optional<EarningAllocationEntity> findByIdForUpdate(@Param("earningId") UUID earningId);

    @Query("""
            SELECT COALESCE(SUM(a.pendingPaise), 0),
                   COALESCE(SUM(a.availablePaise), 0),
                   COALESCE(SUM(a.payoutRequestedPaise), 0),
                   COALESCE(SUM(a.paidPaise), 0),
                   COALESCE(SUM(a.heldPaise), 0),
                   COALESCE(SUM(a.reversedPaise), 0)
            FROM EarningAllocationEntity a
            JOIN ListenerEarningEntity e ON e.id = a.earningId
            WHERE e.listenerId = :listenerId
            """)
    List<Object[]> sumAllocationsForListener(@Param("listenerId") UUID listenerId);
}
