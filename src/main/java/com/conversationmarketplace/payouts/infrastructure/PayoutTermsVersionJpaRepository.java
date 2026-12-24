package com.conversationmarketplace.payouts.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PayoutTermsVersionJpaRepository extends JpaRepository<PayoutTermsVersionEntity, UUID> {
    Optional<PayoutTermsVersionEntity> findFirstByEffectiveAtLessThanEqualOrderByEffectiveAtDescCreatedAtDesc(Instant at);
}
