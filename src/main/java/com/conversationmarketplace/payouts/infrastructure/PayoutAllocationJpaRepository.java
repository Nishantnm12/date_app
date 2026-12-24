package com.conversationmarketplace.payouts.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PayoutAllocationJpaRepository extends JpaRepository<PayoutAllocationEntity, UUID> {
    List<PayoutAllocationEntity> findByPayoutIdOrderByEarningIdAsc(UUID payoutId);
}
