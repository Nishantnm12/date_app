package com.conversationmarketplace.customer.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CustomerLanguageJpaRepository extends JpaRepository<CustomerLanguageEntity, CustomerLanguageEntity.CustomerLanguageId> {
    List<CustomerLanguageEntity> findByIdCustomerId(UUID customerId);

    void deleteByIdCustomerId(UUID customerId);
}
