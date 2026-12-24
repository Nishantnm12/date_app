package com.conversationmarketplace.catalog.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "avatar_catalog", schema = "platform")
public class AvatarCatalogEntity {
    @Id
    private UUID id;
    @Column(nullable = false, unique = true, length = 64)
    private String code;
    @Column(name = "display_label", nullable = false, length = 100)
    private String displayLabel;
    @Column(name = "asset_key", nullable = false, length = 255)
    private String assetKey;
    @Column(nullable = false)
    private boolean active;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AvatarCatalogEntity() {
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getDisplayLabel() { return displayLabel; }
    public String getAssetKey() { return assetKey; }
    public boolean isActive() { return active; }
}
