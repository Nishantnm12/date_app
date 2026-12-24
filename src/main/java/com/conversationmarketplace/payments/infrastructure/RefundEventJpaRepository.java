package com.conversationmarketplace.payments.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RefundEventJpaRepository extends JpaRepository<RefundEventEntity, UUID> {
    List<RefundEventEntity> findByRefundIdOrderByOccurredAtAsc(UUID refundId);
}
