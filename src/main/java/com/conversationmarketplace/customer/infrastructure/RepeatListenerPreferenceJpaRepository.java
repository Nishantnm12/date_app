package com.conversationmarketplace.customer.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RepeatListenerPreferenceJpaRepository extends JpaRepository<RepeatListenerPreferenceEntity, RepeatListenerPreferenceEntity.RepeatListenerId> {
    List<RepeatListenerPreferenceEntity> findByIdCustomerIdOrderByCreatedAtDesc(UUID customerId);
}
