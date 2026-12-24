package com.conversationmarketplace.customer.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customer_preferences", schema = "platform")
public class CustomerPreferenceEntity {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "intent_id", nullable = false)
    private UUID intentId;

    @Column(name = "preferred_style_id", nullable = false)
    private UUID preferredStyleId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected CustomerPreferenceEntity() {
    }

    public CustomerPreferenceEntity(UUID userId, UUID intentId, UUID preferredStyleId, Instant updatedAt) {
        this.userId = userId;
        this.intentId = intentId;
        this.preferredStyleId = preferredStyleId;
        this.updatedAt = updatedAt;
    }

    public UUID getUserId() { return userId; }
    public UUID getIntentId() { return intentId; }
    public void setIntentId(UUID intentId) { this.intentId = intentId; }
    public UUID getPreferredStyleId() { return preferredStyleId; }
    public void setPreferredStyleId(UUID preferredStyleId) { this.preferredStyleId = preferredStyleId; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
