package com.conversationmarketplace.users.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DeletionRequestJpaRepository extends JpaRepository<DeletionRequestEntity, UUID> {
    Optional<DeletionRequestEntity> findByIdAndUserId(UUID id, UUID userId);

    Optional<DeletionRequestEntity> findByOpaqueTokenDigest(String opaqueTokenDigest);
}
