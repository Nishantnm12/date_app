package com.conversationmarketplace.rtc.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.*;

class RtcRoomRulesTest {
    @Test
    void forbidsVideoOrRecordingAndRejectsClosedOrStaleRoomTokens() {
        assertThatCode(() -> RtcRoomRules.assertAudioOnlyNoRecording(true, false)).doesNotThrowAnyException();
        assertThatThrownBy(() -> RtcRoomRules.assertAudioOnlyNoRecording(false, false))
                .hasMessage("RTC_RECORDING_OR_VIDEO_FORBIDDEN");
        assertThatThrownBy(() -> RtcRoomRules.assertAudioOnlyNoRecording(true, true))
                .hasMessage("RTC_RECORDING_OR_VIDEO_FORBIDDEN");

        assertThat(RtcRoomRules.canMintToken("PROVISIONED", 1L, 1L)).isTrue();
        assertThat(RtcRoomRules.canMintToken("PROVISIONED", 2L, 1L)).isFalse();
        assertThat(RtcRoomRules.canMintToken("CLOSED", 1L, 1L)).isFalse();

        Instant t = Instant.parse("2026-12-25T00:00:00Z");
        assertThat(RtcRoomRules.isValidConnectionWindow(t, t.plusSeconds(10))).isTrue();
        assertThat(RtcRoomRules.isValidConnectionWindow(t, t.minusSeconds(1))).isFalse();
    }
}
