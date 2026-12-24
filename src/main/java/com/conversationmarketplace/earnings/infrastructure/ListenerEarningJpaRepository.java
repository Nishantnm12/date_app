package com.conversationmarketplace.earnings.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ListenerEarningJpaRepository extends JpaRepository<ListenerEarningEntity, UUID> {
    Optional<ListenerEarningEntity> findBySessionId(UUID sessionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM ListenerEarningEntity e WHERE e.id = :id")
    Optional<ListenerEarningEntity> findByIdForUpdate(@Param("id") UUID id);

    List<ListenerEarningEntity> findByListenerIdOrderByCreatedAtDescIdDesc(UUID listenerId, Pageable pageable);

    List<ListenerEarningEntity> findByListenerId(UUID listenerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM ListenerEarningEntity e WHERE e.listenerId = :listenerId ORDER BY e.id ASC")
    List<ListenerEarningEntity> findByListenerIdOrderByIdAscForUpdate(@Param("listenerId") UUID listenerId);
}
