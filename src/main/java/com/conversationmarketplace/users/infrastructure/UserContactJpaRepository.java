package com.conversationmarketplace.users.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserContactJpaRepository extends JpaRepository<UserContactEntity, UUID> {
    Optional<UserContactEntity> findByPhoneLookupDigest(String phoneLookupDigest);

    Optional<UserContactEntity> findByUserId(UUID userId);
}
