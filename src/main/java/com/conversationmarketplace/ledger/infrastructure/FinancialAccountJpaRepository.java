package com.conversationmarketplace.ledger.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FinancialAccountJpaRepository extends JpaRepository<FinancialAccountEntity, UUID> {
    Optional<FinancialAccountEntity> findByOwnerUserIdAndCodeAndCurrency(UUID ownerUserId, String code, String currency);

    Optional<FinancialAccountEntity> findByOwnerUserIdIsNullAndCodeAndCurrency(String code, String currency);

    List<FinancialAccountEntity> findByOwnerUserId(UUID ownerUserId);
}
