package com.conversationmarketplace.reconciliation.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReconciliationItemJpaRepository extends JpaRepository<ReconciliationItemEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM ReconciliationItemEntity i WHERE i.id = :id")
    Optional<ReconciliationItemEntity> findByIdForUpdate(@Param("id") UUID id);

    List<ReconciliationItemEntity> findByRunIdOrderByCreatedAtAscIdAsc(UUID runId);
}
