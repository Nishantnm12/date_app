package com.conversationmarketplace.customer.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "repeat_listener_preferences", schema = "platform")
public class RepeatListenerPreferenceEntity {
    @EmbeddedId
    private RepeatListenerId id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RepeatListenerPreferenceEntity() {
    }

    public RepeatListenerPreferenceEntity(UUID customerId, UUID listenerId, Instant createdAt) {
        this.id = new RepeatListenerId(customerId, listenerId);
        this.createdAt = createdAt;
    }

    public RepeatListenerId getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }

    @Embeddable
    public record RepeatListenerId(
            @Column(name = "customer_id", nullable = false) UUID customerId,
            @Column(name = "listener_id", nullable = false) UUID listenerId
    ) implements Serializable {
    }
}
