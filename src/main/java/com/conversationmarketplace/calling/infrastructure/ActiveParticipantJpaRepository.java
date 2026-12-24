package com.conversationmarketplace.calling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

public interface ActiveParticipantJpaRepository extends JpaRepository<ActiveParticipantEntity, UUID> {
    @Modifying
    @Query("delete from ActiveParticipantEntity a where a.sessionId = :sessionId and a.reservationEpoch = :epoch")
    int releaseBySessionAndEpoch(UUID sessionId, long epoch);

    boolean existsByUserId(UUID userId);
}
