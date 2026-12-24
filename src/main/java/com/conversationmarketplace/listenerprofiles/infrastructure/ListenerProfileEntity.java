package com.conversationmarketplace.listenerprofiles.infrastructure;

import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "listener_profiles", schema = "platform")
public class ListenerProfileEntity {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "approved_application_id", nullable = false, unique = true)
    private UUID approvedApplicationId;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(length = 500)
    private String bio;

    @Column(name = "avatar_catalog_id", nullable = false)
    private UUID avatarCatalogId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ListenerProfileStatus status;

    @Column(name = "quality_projection", nullable = false, precision = 4, scale = 2)
    private BigDecimal qualityProjection;

    @Column(name = "reliability_projection", nullable = false, precision = 4, scale = 2)
    private BigDecimal reliabilityProjection;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected ListenerProfileEntity() {
    }

    public ListenerProfileEntity(
            UUID userId,
            UUID approvedApplicationId,
            String displayName,
            String bio,
            UUID avatarCatalogId,
            ListenerProfileStatus status,
            Instant now) {
        this.userId = userId;
        this.approvedApplicationId = approvedApplicationId;
        this.displayName = displayName;
        this.bio = bio;
        this.avatarCatalogId = avatarCatalogId;
        this.status = status;
        this.qualityProjection = new BigDecimal("5.00");
        this.reliabilityProjection = new BigDecimal("1.00");
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getUserId() { return userId; }
    public UUID getApprovedApplicationId() { return approvedApplicationId; }
    public void setApprovedApplicationId(UUID approvedApplicationId) { this.approvedApplicationId = approvedApplicationId; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public UUID getAvatarCatalogId() { return avatarCatalogId; }
    public void setAvatarCatalogId(UUID avatarCatalogId) { this.avatarCatalogId = avatarCatalogId; }
    public ListenerProfileStatus getStatus() { return status; }
    public void setStatus(ListenerProfileStatus status) { this.status = status; }
    public BigDecimal getQualityProjection() { return qualityProjection; }
    public BigDecimal getReliabilityProjection() { return reliabilityProjection; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
