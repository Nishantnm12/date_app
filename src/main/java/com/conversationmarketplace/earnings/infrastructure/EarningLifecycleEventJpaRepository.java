package com.conversationmarketplace.earnings.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EarningLifecycleEventJpaRepository extends JpaRepository<EarningLifecycleEventEntity, UUID> {
    List<EarningLifecycleEventEntity> findByEarningIdOrderByOccurredAtAsc(UUID earningId);
}
