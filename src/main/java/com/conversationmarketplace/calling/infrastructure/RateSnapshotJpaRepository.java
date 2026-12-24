package com.conversationmarketplace.calling.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RateSnapshotJpaRepository extends JpaRepository<RateSnapshotEntity, UUID> {
}
