package com.conversationmarketplace.listenerprofiles.infrastructure;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "listener_intents", schema = "platform")
public class ListenerIntentEntity {
    @EmbeddedId
    private ListenerIntentId id;

    protected ListenerIntentEntity() {
    }

    public ListenerIntentEntity(UUID listenerId, UUID intentId) {
        this.id = new ListenerIntentId(listenerId, intentId);
    }

    public ListenerIntentId getId() { return id; }

    @Embeddable
    public record ListenerIntentId(
            @Column(name = "listener_id", nullable = false) UUID listenerId,
            @Column(name = "intent_id", nullable = false) UUID intentId
    ) implements Serializable {
    }
}
