package com.conversationmarketplace.discovery.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface MatchAttemptJpaRepository extends JpaRepository<MatchAttemptEntity, UUID> {
    Optional<MatchAttemptEntity> findByCustomerIdAndIdempotencyKey(UUID customerId, String idempotencyKey);
}
