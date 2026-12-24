package com.conversationmarketplace.reporting.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BlockJpaRepository extends JpaRepository<BlockEntity, UUID> {
    Optional<BlockEntity> findByBlockerIdAndBlockedId(UUID blockerId, UUID blockedId);

    List<BlockEntity> findByBlockerIdAndActiveTrueOrderByUpdatedAtDesc(UUID blockerId);

    @Query("select count(b) > 0 from BlockEntity b where b.active = true and "
            + "((b.blockerId = :userA and b.blockedId = :userB) or (b.blockerId = :userB and b.blockedId = :userA))")
    boolean existsActiveBlockBetween(UUID userA, UUID userB);

    @Query("select b from BlockEntity b where b.active = true and (b.blockerId = :userId or b.blockedId = :userId)")
    List<BlockEntity> findAllActiveInvolving(UUID userId);
}
