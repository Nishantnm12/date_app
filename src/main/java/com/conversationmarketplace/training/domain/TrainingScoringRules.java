package com.conversationmarketplace.training.domain;

/** Pure domain rules for scenario assessment scoring and retry eligibility. */
public final class TrainingScoringRules {
    private TrainingScoringRules() {
    }

    public static int computeScorePercent(int totalQuestions, int correctAnswers) {
        if (totalQuestions <= 0) {
            throw new IllegalArgumentException("EMPTY_ASSESSMENT");
        }
        return (int) Math.round((correctAnswers * 100.0) / totalQuestions);
    }

    public static boolean isPassing(int scorePercent, int passScorePercent) {
        return scorePercent >= passScorePercent;
    }

    public static boolean canStartNewAttempt(long priorAttempts, int maxAttempts, boolean alreadyPassed) {
        return !alreadyPassed && priorAttempts < maxAttempts;
    }
}
