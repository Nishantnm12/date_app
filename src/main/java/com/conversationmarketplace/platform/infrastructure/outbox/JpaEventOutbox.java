package com.conversationmarketplace.platform.infrastructure.outbox;

import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JpaEventOutbox implements EventOutbox {
    private final EntityManager entityManager;
    private final ObjectMapper objectMapper;

    JpaEventOutbox(EntityManager entityManager, ObjectMapper objectMapper) {
        this.entityManager = entityManager;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(OutboxEvent event) {
        try {
            if (!objectMapper.reader().with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(event.payload()).isObject()) {
                throw new IllegalArgumentException("Event payload must be a JSON object");
            }
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Event payload must be a JSON object");
        }
        entityManager.persist(new OutboxEventEntity(event));
        entityManager.flush();
    }
}
