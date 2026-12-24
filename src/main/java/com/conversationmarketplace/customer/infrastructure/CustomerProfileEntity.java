package com.conversationmarketplace.customer.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customer_profiles", schema = "platform")
public class CustomerProfileEntity {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(name = "avatar_catalog_id", nullable = false)
    private UUID avatarCatalogId;

    @Column(name = "daily_spend_limit_paise")
    private Long dailySpendLimitPaise;

    @Column(name = "weekly_spend_limit_paise")
    private Long weeklySpendLimitPaise;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected CustomerProfileEntity() {
    }

    public CustomerProfileEntity(
            UUID userId,
            String displayName,
            UUID avatarCatalogId,
            Long dailySpendLimitPaise,
            Long weeklySpendLimitPaise,
            Instant now) {
        this.userId = userId;
        this.displayName = displayName;
        this.avatarCatalogId = avatarCatalogId;
        this.dailySpendLimitPaise = dailySpendLimitPaise;
        this.weeklySpendLimitPaise = weeklySpendLimitPaise;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getUserId() { return userId; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public UUID getAvatarCatalogId() { return avatarCatalogId; }
    public void setAvatarCatalogId(UUID avatarCatalogId) { this.avatarCatalogId = avatarCatalogId; }
    public Long getDailySpendLimitPaise() { return dailySpendLimitPaise; }
    public void setDailySpendLimitPaise(Long dailySpendLimitPaise) { this.dailySpendLimitPaise = dailySpendLimitPaise; }
    public Long getWeeklySpendLimitPaise() { return weeklySpendLimitPaise; }
    public void setWeeklySpendLimitPaise(Long weeklySpendLimitPaise) { this.weeklySpendLimitPaise = weeklySpendLimitPaise; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
