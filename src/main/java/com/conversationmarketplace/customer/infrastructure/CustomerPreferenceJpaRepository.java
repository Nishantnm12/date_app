package com.conversationmarketplace.customer.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CustomerPreferenceJpaRepository extends JpaRepository<CustomerPreferenceEntity, UUID> {
}
