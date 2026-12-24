package com.conversationmarketplace.identity.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenJpaRepository extends JpaRepository<RefreshTokenEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RefreshTokenEntity r where r.tokenDigest = :tokenDigest")
    Optional<RefreshTokenEntity> findByTokenDigestForUpdate(String tokenDigest);

    @Modifying
    @Query("update RefreshTokenEntity r set r.revokedAt = :now where r.familyId = :familyId and r.revokedAt is null")
    int revokeFamily(UUID familyId, Instant now);

    @Modifying
    @Query("update RefreshTokenEntity r set r.revokedAt = :now where r.authSessionId = :sessionId and r.revokedAt is null")
    int revokeSessionTokens(UUID sessionId, Instant now);
}
