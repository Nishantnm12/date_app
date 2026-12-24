package com.conversationmarketplace.payments.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SpendingFenceJpaRepository extends JpaRepository<SpendingFenceEntity, UUID> {
}
