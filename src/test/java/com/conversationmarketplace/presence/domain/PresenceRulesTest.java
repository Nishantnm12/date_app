package com.conversationmarketplace.presence.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class PresenceRulesTest {
    @Test
    void validatesSlotWindowsTimeZonesAndReservationFreeCheck() {
        Instant t1 = Instant.parse("2026-12-25T10:00:00Z");
        Instant t2 = Instant.parse("2026-12-25T11:00:00Z");
        assertThatCode(() -> PresenceRules.validateSlotWindow(t1, t2, "Asia/Kolkata")).doesNotThrowAnyException();
        assertThatThrownBy(() -> PresenceRules.validateSlotWindow(t2, t1, "Asia/Kolkata"))
                .hasMessage("INVALID_AVAILABILITY_SLOT");
        assertThatThrownBy(() -> PresenceRules.validateSlotWindow(t1, t2, "Mars/Olympus"))
                .hasMessage("INVALID_TIME_ZONE");

        assertThat(PresenceRules.hasFreeReservationSlot(null, null, t1)).isTrue();
        assertThat(PresenceRules.hasFreeReservationSlot(UUID.randomUUID(), t2, t1)).isFalse();
        assertThat(PresenceRules.hasFreeReservationSlot(UUID.randomUUID(), t1.minusSeconds(1), t1)).isTrue();
    }
}
