package com.conversationmarketplace.verification.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface VerificationRecordJpaRepository extends JpaRepository<VerificationRecordEntity, UUID> {
    Optional<VerificationRecordEntity> findTopByApplicationIdOrderByCreatedAtDesc(UUID applicationId);

    Optional<VerificationRecordEntity> findTopByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<VerificationRecordEntity> findByProviderAndProviderReference(String provider, String providerReference);
}
