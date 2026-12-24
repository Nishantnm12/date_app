package com.conversationmarketplace.training.infrastructure;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "assessment_attempts", schema = "platform")
public class AssessmentAttemptEntity {
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_PASSED = "PASSED";
    public static final String STATUS_FAILED = "FAILED";

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "application_id", nullable = false)
    private UUID applicationId;

    @Column(name = "assessment_id", nullable = false)
    private UUID assessmentId;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Column(name = "score_percent")
    private Integer scorePercent;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected AssessmentAttemptEntity() {
    }

    public AssessmentAttemptEntity(UUID id, UUID userId, UUID applicationId, UUID assessmentId, int attemptNumber, Instant startedAt) {
        this.id = id;
        this.userId = userId;
        this.applicationId = applicationId;
        this.assessmentId = assessmentId;
        this.attemptNumber = attemptNumber;
        this.status = STATUS_IN_PROGRESS;
        this.startedAt = startedAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getApplicationId() { return applicationId; }
    public UUID getAssessmentId() { return assessmentId; }
    public int getAttemptNumber() { return attemptNumber; }
    public Integer getScorePercent() { return scorePercent; }
    public void setScorePercent(Integer scorePercent) { this.scorePercent = scorePercent; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
}
