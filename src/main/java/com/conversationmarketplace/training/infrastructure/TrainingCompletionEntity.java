package com.conversationmarketplace.training.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "training_completions", schema = "platform")
public class TrainingCompletionEntity {
    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "application_id", nullable = false)
    private UUID applicationId;

    @Column(name = "module_id", nullable = false)
    private UUID moduleId;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    protected TrainingCompletionEntity() {
    }

    public TrainingCompletionEntity(UUID id, UUID userId, UUID applicationId, UUID moduleId, Instant completedAt) {
        this.id = id;
        this.userId = userId;
        this.applicationId = applicationId;
        this.moduleId = moduleId;
        this.completedAt = completedAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getApplicationId() { return applicationId; }
    public UUID getModuleId() { return moduleId; }
    public Instant getCompletedAt() { return completedAt; }
}
