package com.conversationmarketplace.identity.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface OtpChallengeJpaRepository extends JpaRepository<OtpChallengeEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from OtpChallengeEntity c where c.id = :id")
    Optional<OtpChallengeEntity> findByIdForUpdate(UUID id);
}
