package com.conversationmarketplace.discovery.infrastructure;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ranking_configurations", schema = "platform")
public class RankingConfigurationEntity {
    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 32)
    private String version;

    @Column(name = "intent_weight", nullable = false, precision = 5, scale = 4)
    private BigDecimal intentWeight;

    @Column(name = "language_weight", nullable = false, precision = 5, scale = 4)
    private BigDecimal languageWeight;

    @Column(name = "style_weight", nullable = false, precision = 5, scale = 4)
    private BigDecimal styleWeight;

    @Column(name = "availability_weight", nullable = false, precision = 5, scale = 4)
    private BigDecimal availabilityWeight;

    @Column(name = "reliability_weight", nullable = false, precision = 5, scale = 4)
    private BigDecimal reliabilityWeight;

    @Column(name = "quality_weight", nullable = false, precision = 5, scale = 4)
    private BigDecimal qualityWeight;

    @Column(name = "repeat_weight", nullable = false, precision = 5, scale = 4)
    private BigDecimal repeatWeight;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(nullable = false, length = 255)
    private String reason;

    @Column(name = "effective_at", nullable = false)
    private Instant effectiveAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected RankingConfigurationEntity() {
    }

    public RankingConfigurationEntity(
            UUID id, String version, BigDecimal intentWeight, BigDecimal languageWeight,
            BigDecimal styleWeight, BigDecimal availabilityWeight, BigDecimal reliabilityWeight,
            BigDecimal qualityWeight, BigDecimal repeatWeight, boolean active,
            UUID approvedBy, String reason, Instant effectiveAt, Instant createdAt) {
        this.id = id;
        this.version = version;
        this.intentWeight = intentWeight;
        this.languageWeight = languageWeight;
        this.styleWeight = styleWeight;
        this.availabilityWeight = availabilityWeight;
        this.reliabilityWeight = reliabilityWeight;
        this.qualityWeight = qualityWeight;
        this.repeatWeight = repeatWeight;
        this.active = active;
        this.approvedBy = approvedBy;
        this.reason = reason;
        this.effectiveAt = effectiveAt;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getVersion() { return version; }
    public BigDecimal getIntentWeight() { return intentWeight; }
    public BigDecimal getLanguageWeight() { return languageWeight; }
    public BigDecimal getStyleWeight() { return styleWeight; }
    public BigDecimal getAvailabilityWeight() { return availabilityWeight; }
    public BigDecimal getReliabilityWeight() { return reliabilityWeight; }
    public BigDecimal getQualityWeight() { return qualityWeight; }
    public BigDecimal getRepeatWeight() { return repeatWeight; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
