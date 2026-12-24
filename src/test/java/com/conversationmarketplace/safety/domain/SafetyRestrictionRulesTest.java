package com.conversationmarketplace.safety.domain;

import com.conversationmarketplace.safety.contracts.RestrictionScope;
import com.conversationmarketplace.safety.contracts.RestrictionStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SafetyRestrictionRulesTest {
    @Test
    void warningDoesNotBlockCallingWhileSuspensionsAndActiveTempRestrictionsDo() {
        Instant now = Instant.parse("2026-12-25T00:00:00Z");
        assertThat(SafetyRestrictionRules.isEffectiveCallingBlock(
                RestrictionScope.WARNING, RestrictionStatus.ACTIVE, now.minusSeconds(10), null, now)).isFalse();
        assertThat(SafetyRestrictionRules.isEffectiveCallingBlock(
                RestrictionScope.CALL_SUSPENSION, RestrictionStatus.ACTIVE, now.minusSeconds(10), null, now)).isTrue();
        assertThat(SafetyRestrictionRules.isEffectiveCallingBlock(
                RestrictionScope.TEMPORARY_RESTRICTION, RestrictionStatus.ACTIVE, now.minusSeconds(60), now.minusSeconds(1), now)).isFalse();
        assertThat(SafetyRestrictionRules.suspendsAccount(RestrictionScope.ACCOUNT_SUSPENSION)).isTrue();
        assertThat(SafetyRestrictionRules.suspendsAccount(RestrictionScope.CALL_SUSPENSION)).isFalse();

        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> SafetyRestrictionRules.validateApply(id, id, RestrictionScope.WARNING, now, null, "self"))
                .hasMessage("SELF_RESTRICTION_FORBIDDEN");
        assertThatThrownBy(() -> SafetyRestrictionRules.validateApply(
                UUID.randomUUID(), id, RestrictionScope.TEMPORARY_RESTRICTION, now, null, "missing end"))
                .hasMessage("TEMPORARY_RESTRICTION_REQUIRES_END_TIME");
    }
}
