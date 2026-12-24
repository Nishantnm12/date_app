package com.conversationmarketplace.training.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** DTO views for training modules and scenario assessments; answer keys are never serialized to applicants. */
public final class TrainingViews {
    private TrainingViews() {
    }

    public record OptionView(UUID id, int optionOrder, String optionText) {
    }

    public record QuestionView(UUID id, int questionOrder, String scenarioPrompt, List<OptionView> options) {
    }

    public record AssessmentSummaryView(
            UUID id,
            String version,
            int passScorePercent,
            int maxAttempts,
            String passPolicyVersion,
            boolean passed,
            long attemptsUsed
    ) {
    }

    public record TrainingModuleView(
            UUID id,
            String code,
            String version,
            String title,
            String contentMarkdown,
            boolean completed,
            Instant completedAt,
            List<AssessmentSummaryView> assessments
    ) {
    }

    public record TrainingCompletionView(UUID id, UUID applicationId, UUID moduleId, Instant completedAt) {
    }

    public record AssessmentAttemptView(
            UUID id,
            UUID applicationId,
            UUID assessmentId,
            int attemptNumber,
            String status,
            Integer scorePercent,
            Instant startedAt,
            Instant submittedAt,
            List<QuestionView> questions
    ) {
    }
}
