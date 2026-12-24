package com.conversationmarketplace.listenerprofiles.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ListenerLanguageJpaRepository extends JpaRepository<ListenerLanguageEntity, UUID> {
    List<ListenerLanguageEntity> findByListenerId(UUID listenerId);

    void deleteByListenerId(UUID listenerId);
}
