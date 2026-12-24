package com.conversationmarketplace.listenerprofiles.infrastructure;

import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ListenerProfileJpaRepository extends JpaRepository<ListenerProfileEntity, UUID> {
    List<ListenerProfileEntity> findByStatus(ListenerProfileStatus status);
}
