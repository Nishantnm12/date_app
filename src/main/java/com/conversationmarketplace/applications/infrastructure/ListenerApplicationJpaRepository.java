package com.conversationmarketplace.applications.infrastructure;

import com.conversationmarketplace.applications.contracts.ListenerApplicationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ListenerApplicationJpaRepository extends JpaRepository<ListenerApplicationEntity, UUID> {
    Optional<ListenerApplicationEntity> findByIdAndUserId(UUID id, UUID userId);

    Optional<ListenerApplicationEntity> findFirstByUserIdAndStatusIn(UUID userId, Collection<ListenerApplicationStatus> statuses);

    List<ListenerApplicationEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Page<ListenerApplicationEntity> findByStatus(ListenerApplicationStatus status, Pageable pageable);
}
