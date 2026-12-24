package com.conversationmarketplace.applications.infrastructure;

import com.conversationmarketplace.applications.contracts.ListenerApplicationStatus;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "listener_applications", schema = "platform")
public class ListenerApplicationEntity {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ListenerApplicationStatus status;

    @Column(name = "declared_age", nullable = false)
    private int declaredAge;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(length = 500)
    private String bio;

    @Column(name = "avatar_catalog_id")
    private UUID avatarCatalogId;

    @Column(name = "availability_summary", nullable = false, length = 255)
    private String availabilitySummary;

    @Column(name = "policy_version", nullable = false, length = 32)
    private String policyVersion;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "reviewer_id")
    private UUID reviewerId;

    @Column(name = "decision_reason", length = 255)
    private String decisionReason;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected ListenerApplicationEntity() {
    }

    public ListenerApplicationEntity(
            UUID id,
            UUID userId,
            int declaredAge,
            String displayName,
            String bio,
            UUID avatarCatalogId,
            String availabilitySummary,
            String policyVersion,
            Instant now) {
        this.id = id;
        this.userId = userId;
        this.status = ListenerApplicationStatus.DRAFT;
        this.declaredAge = declaredAge;
        this.displayName = displayName;
        this.bio = bio;
        this.avatarCatalogId = avatarCatalogId;
        this.availabilitySummary = availabilitySummary;
        this.policyVersion = policyVersion;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public ListenerApplicationStatus getStatus() { return status; }
    public void setStatus(ListenerApplicationStatus status) { this.status = status; }
    public int getDeclaredAge() { return declaredAge; }
    public void setDeclaredAge(int declaredAge) { this.declaredAge = declaredAge; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public UUID getAvatarCatalogId() { return avatarCatalogId; }
    public void setAvatarCatalogId(UUID avatarCatalogId) { this.avatarCatalogId = avatarCatalogId; }
    public String getAvailabilitySummary() { return availabilitySummary; }
    public void setAvailabilitySummary(String availabilitySummary) { this.availabilitySummary = availabilitySummary; }
    public String getPolicyVersion() { return policyVersion; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public UUID getReviewerId() { return reviewerId; }
    public void setReviewerId(UUID reviewerId) { this.reviewerId = reviewerId; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
    public Instant getDecidedAt() { return decidedAt; }
    public void setDecidedAt(Instant decidedAt) { this.decidedAt = decidedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
