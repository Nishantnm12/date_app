package com.conversationmarketplace.users.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ConsentRecordJpaRepository extends JpaRepository<ConsentRecordEntity, UUID> {
    List<ConsentRecordEntity> findByUserIdAndRevokedAtIsNull(UUID userId);

    boolean existsByUserIdAndPolicyVersionIdAndRevokedAtIsNull(UUID userId, UUID policyVersionId);
}
