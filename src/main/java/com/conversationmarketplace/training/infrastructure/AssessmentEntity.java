package com.conversationmarketplace.training.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "assessments", schema = "platform")
public class AssessmentEntity {
    @Id
    private UUID id;

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    @Column(nullable = false, length = 32)
    private String version;

    @Column(name = "pass_score_percent", nullable = false)
    private int passScorePercent;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "pass_policy_version", nullable = false, length = 32)
    private String passPolicyVersion;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AssessmentEntity() {
    }

    public AssessmentEntity(
            UUID id, UUID moduleId, String version, int passScorePercent,
            int maxAttempts, String passPolicyVersion, boolean active, Instant createdAt) {
        this.id = id;
        this.moduleId = moduleId;
        this.version = version;
        this.passScorePercent = passScorePercent;
        this.maxAttempts = maxAttempts;
        this.passPolicyVersion = passPolicyVersion;
        this.active = active;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getModuleId() { return moduleId; }
    public String getVersion() { return version; }
    public int getPassScorePercent() { return passScorePercent; }
    public int getMaxAttempts() { return maxAttempts; }
    public String getPassPolicyVersion() { return passPolicyVersion; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
