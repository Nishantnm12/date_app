package com.conversationmarketplace.users.infrastructure;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "consent_records", schema = "platform")
public class ConsentRecordEntity {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "policy_version_id", nullable = false)
    private UUID policyVersionId;

    @Column(name = "accepted_at", nullable = false)
    private Instant acceptedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ConsentRecordEntity() {
    }

    public ConsentRecordEntity(UUID id, UUID userId, UUID policyVersionId, Instant acceptedAt) {
        this.id = id;
        this.userId = userId;
        this.policyVersionId = policyVersionId;
        this.acceptedAt = acceptedAt;
        this.createdAt = acceptedAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getPolicyVersionId() { return policyVersionId; }
    public Instant getAcceptedAt() { return acceptedAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
}
