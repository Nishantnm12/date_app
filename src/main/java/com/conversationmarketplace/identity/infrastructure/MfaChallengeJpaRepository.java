package com.conversationmarketplace.identity.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface MfaChallengeJpaRepository extends JpaRepository<MfaChallengeEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MfaChallengeEntity m where m.id = :id and m.userId = :userId")
    Optional<MfaChallengeEntity> findByIdAndUserIdForUpdate(UUID id, UUID userId);
}
