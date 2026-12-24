package com.conversationmarketplace.training.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TrainingScoringRulesTest {
    @Test
    void computesPercentageChecksPassAndEnforcesRetryLimit() {
        assertThat(TrainingScoringRules.computeScorePercent(2, 2)).isEqualTo(100);
        assertThat(TrainingScoringRules.computeScorePercent(2, 1)).isEqualTo(50);
        assertThat(TrainingScoringRules.isPassing(100, 100)).isTrue();
        assertThat(TrainingScoringRules.isPassing(50, 100)).isFalse();
        assertThat(TrainingScoringRules.canStartNewAttempt(0, 3, false)).isTrue();
        assertThat(TrainingScoringRules.canStartNewAttempt(3, 3, false)).isFalse();
        assertThat(TrainingScoringRules.canStartNewAttempt(1, 3, true)).isFalse();
        assertThatThrownBy(() -> TrainingScoringRules.computeScorePercent(0, 0)).hasMessage("EMPTY_ASSESSMENT");
    }
}
