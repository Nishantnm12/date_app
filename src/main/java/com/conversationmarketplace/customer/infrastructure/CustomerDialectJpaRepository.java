package com.conversationmarketplace.customer.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CustomerDialectJpaRepository extends JpaRepository<CustomerDialectEntity, CustomerDialectEntity.CustomerDialectId> {
    List<CustomerDialectEntity> findByIdCustomerId(UUID customerId);

    void deleteByIdCustomerId(UUID customerId);
}
