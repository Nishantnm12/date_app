package com.conversationmarketplace.identity.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AuthSessionJpaRepository extends JpaRepository<AuthSessionEntity, UUID> {
    List<AuthSessionEntity> findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(UUID userId);

    List<AuthSessionEntity> findByUserIdAndRevokedAtIsNull(UUID userId);

    Optional<AuthSessionEntity> findByIdAndUserId(UUID id, UUID userId);
}
