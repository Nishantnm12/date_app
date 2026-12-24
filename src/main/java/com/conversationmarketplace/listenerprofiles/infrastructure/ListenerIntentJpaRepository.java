package com.conversationmarketplace.listenerprofiles.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ListenerIntentJpaRepository extends JpaRepository<ListenerIntentEntity, ListenerIntentEntity.ListenerIntentId> {
    List<ListenerIntentEntity> findByIdListenerId(UUID listenerId);

    void deleteByIdListenerId(UUID listenerId);
}
