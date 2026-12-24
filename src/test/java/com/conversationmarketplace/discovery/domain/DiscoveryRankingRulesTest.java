package com.conversationmarketplace.discovery.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DiscoveryRankingRulesTest {
    @Test
    void hardEligibilityNeverBypassedAndRankingDeterministicallyScoresSevenFactors() {
        UUID customer = UUID.randomUUID();
        UUID listener = UUID.randomUUID();
        UUID intent = UUID.randomUUID();
        UUID lang = UUID.randomUUID();
        UUID style = UUID.randomUUID();

        assertThat(DiscoveryRankingRules.passesHardEligibility(
                customer, listener, true, true, false, false,
                intent, Set.of(lang), Set.of(intent), Set.of(lang))).isTrue();
        // Bilateral block, safety restriction, offline, or unapproved always fail hard filter
        assertThat(DiscoveryRankingRules.passesHardEligibility(
                customer, listener, true, true, true, false,
                intent, Set.of(lang), Set.of(intent), Set.of(lang))).isFalse();
        assertThat(DiscoveryRankingRules.passesHardEligibility(
                customer, listener, true, true, false, true,
                intent, Set.of(lang), Set.of(intent), Set.of(lang))).isFalse();
        assertThat(DiscoveryRankingRules.passesHardEligibility(
                customer, listener, true, false, false, false,
                intent, Set.of(lang), Set.of(intent), Set.of(lang))).isFalse();
        assertThat(DiscoveryRankingRules.passesHardEligibility(
                customer, customer, true, true, false, false,
                intent, Set.of(lang), Set.of(intent), Set.of(lang))).isFalse();

        var weights = new DiscoveryRankingRules.RankingWeights(0.2, 0.2, 0.15, 0.15, 0.1, 0.1, 0.1);
        double repeatScore = DiscoveryRankingRules.scoreCandidate(
                weights, intent, style, Set.of(lang), Map.of(),
                Set.of(intent), Set.of(style), Set.of(lang), Map.of(),
                true, BigDecimal.ONE, new BigDecimal("5.00"), true);
        double nonRepeatScore = DiscoveryRankingRules.scoreCandidate(
                weights, intent, style, Set.of(lang), Map.of(),
                Set.of(intent), Set.of(style), Set.of(lang), Map.of(),
                true, BigDecimal.ONE, new BigDecimal("5.00"), false);

        assertThat(repeatScore).isEqualTo(1.0);
        assertThat(nonRepeatScore).isEqualTo(0.9);
        assertThatThrownBy(() -> new DiscoveryRankingRules.RankingWeights(-0.1, 0.5, 0.5, 0, 0, 0, 0))
                .hasMessage("NEGATIVE_RANKING_WEIGHT");
    }
}
