package com.conversationmarketplace.payouts.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayoutBeneficiaryJpaRepository extends JpaRepository<PayoutBeneficiaryEntity, UUID> {
    Optional<PayoutBeneficiaryEntity> findByIdAndListenerId(UUID id, UUID listenerId);

    List<PayoutBeneficiaryEntity> findByListenerIdOrderByCreatedAtDesc(UUID listenerId);
}
