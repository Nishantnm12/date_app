package com.conversationmarketplace.reconciliation.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReconciliationRunJpaRepository extends JpaRepository<ReconciliationRunEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ReconciliationRunEntity r WHERE r.id = :id")
    Optional<ReconciliationRunEntity> findByIdForUpdate(@Param("id") UUID id);

    List<ReconciliationRunEntity> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);
}
