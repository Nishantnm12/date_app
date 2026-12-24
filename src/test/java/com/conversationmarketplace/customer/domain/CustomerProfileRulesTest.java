package com.conversationmarketplace.customer.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class CustomerProfileRulesTest {
    @Test
    void pseudonymRejectsContactDetailsAndBlanks() {
        assertThat(CustomerProfileRules.validatePseudonym("  QuietRiver  ")).isEqualTo("QuietRiver");
        assertThatThrownBy(() -> CustomerProfileRules.validatePseudonym("   ")).hasMessage("DISPLAY_NAME_REQUIRED");
        assertThatThrownBy(() -> CustomerProfileRules.validatePseudonym("Call 9876543210")).hasMessage("CONTACT_EXCHANGE_PROHIBITED");
        assertThatThrownBy(() -> CustomerProfileRules.validatePseudonym("reach @handle")).hasMessage("CONTACT_EXCHANGE_PROHIBITED");
        assertThatThrownBy(() -> CustomerProfileRules.validatePseudonym("user@example.com")).hasMessage("CONTACT_EXCHANGE_PROHIBITED");
    }

    @Test
    void spendLimitsAndSelfRepeatListenerAreValidated() {
        assertThatCode(() -> CustomerProfileRules.validateSpendLimits(50_000L, 200_000L)).doesNotThrowAnyException();
        assertThatThrownBy(() -> CustomerProfileRules.validateSpendLimits(-1L, 100L)).hasMessage("NEGATIVE_SPEND_LIMIT");
        assertThatThrownBy(() -> CustomerProfileRules.validateSpendLimits(1000L, 500L)).hasMessage("WEEKLY_LIMIT_BELOW_DAILY");

        UUID id = UUID.randomUUID();
        assertThatThrownBy(() -> CustomerProfileRules.validateRepeatListener(id, id)).hasMessage("SELF_REPEAT_LISTENER_FORBIDDEN");
    }
}
