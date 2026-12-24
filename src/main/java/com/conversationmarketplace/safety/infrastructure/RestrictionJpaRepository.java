package com.conversationmarketplace.safety.infrastructure;

import com.conversationmarketplace.safety.contracts.RestrictionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RestrictionJpaRepository extends JpaRepository<RestrictionEntity, UUID> {
    List<RestrictionEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<RestrictionEntity> findByUserIdAndStatus(UUID userId, RestrictionStatus status);

    List<RestrictionEntity> findByUserIdInAndStatus(Collection<UUID> userIds, RestrictionStatus status);
}
