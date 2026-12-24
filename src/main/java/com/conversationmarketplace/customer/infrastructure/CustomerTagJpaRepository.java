package com.conversationmarketplace.customer.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CustomerTagJpaRepository extends JpaRepository<CustomerTagEntity, CustomerTagEntity.CustomerTagId> {
    List<CustomerTagEntity> findByIdCustomerId(UUID customerId);

    void deleteByIdCustomerId(UUID customerId);
}
