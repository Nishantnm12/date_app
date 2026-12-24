package com.conversationmarketplace.calling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BillableIntervalJpaRepository extends JpaRepository<BillableIntervalEntity, UUID> {
    List<BillableIntervalEntity> findBySessionIdOrderByStartAtAsc(UUID sessionId);

    Optional<BillableIntervalEntity> findFirstBySessionIdAndEndAtIsNullOrderByStartAtDesc(UUID sessionId);
}
