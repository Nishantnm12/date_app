package com.conversationmarketplace.payments.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ComplianceApprovalJpaRepository extends JpaRepository<ComplianceApprovalEntity, UUID> {
    List<ComplianceApprovalEntity> findByScopeAndActiveTrue(String scope);
}
