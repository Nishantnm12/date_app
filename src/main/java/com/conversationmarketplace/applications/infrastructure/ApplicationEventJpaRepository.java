package com.conversationmarketplace.applications.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ApplicationEventJpaRepository extends JpaRepository<ApplicationEventEntity, UUID> {
    List<ApplicationEventEntity> findByApplicationIdOrderByOccurredAtAsc(UUID applicationId);
}
