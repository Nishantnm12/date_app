package com.conversationmarketplace.listenerprofiles.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ListenerStyleJpaRepository extends JpaRepository<ListenerStyleEntity, ListenerStyleEntity.ListenerStyleId> {
    List<ListenerStyleEntity> findByIdListenerId(UUID listenerId);

    void deleteByIdListenerId(UUID listenerId);
}
