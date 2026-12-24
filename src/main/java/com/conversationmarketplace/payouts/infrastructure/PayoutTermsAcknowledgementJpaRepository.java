package com.conversationmarketplace.payouts.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PayoutTermsAcknowledgementJpaRepository extends JpaRepository<PayoutTermsAcknowledgementEntity, UUID> {
    Optional<PayoutTermsAcknowledgementEntity> findByListenerIdAndVersionId(UUID listenerId, UUID versionId);
}
