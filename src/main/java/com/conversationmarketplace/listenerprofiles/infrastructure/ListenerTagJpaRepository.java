package com.conversationmarketplace.listenerprofiles.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ListenerTagJpaRepository extends JpaRepository<ListenerTagEntity, ListenerTagEntity.ListenerTagId> {
    List<ListenerTagEntity> findByIdListenerId(UUID listenerId);

    void deleteByIdListenerId(UUID listenerId);
}
