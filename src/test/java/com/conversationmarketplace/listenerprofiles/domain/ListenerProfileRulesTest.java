package com.conversationmarketplace.listenerprofiles.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class ListenerProfileRulesTest {
    @Test
    void validatesTextVoiceAndRateConstraints() {
        assertThat(ListenerProfileRules.validateSafeText("WarmListener", 2, 80, "DISPLAY_NAME")).isEqualTo("WarmListener");
        assertThatThrownBy(() -> ListenerProfileRules.validateSafeText("DM @myhandle", 2, 80, "DISPLAY_NAME"))
                .hasMessage("CONTACT_EXCHANGE_PROHIBITED");
        assertThatThrownBy(() -> ListenerProfileRules.validateSafeText("WhatsApp me anytime", 2, 500, "BIO"))
                .hasMessage("CONTACT_EXCHANGE_PROHIBITED");

        assertThatCode(() -> ListenerProfileRules.validateVoiceMetadata("audio/mpeg", 1024_000L, 30)).doesNotThrowAnyException();
        assertThatThrownBy(() -> ListenerProfileRules.validateVoiceMetadata("video/mp4", 1024L, 15))
                .hasMessage("UNSUPPORTED_VOICE_MIME");
        assertThatThrownBy(() -> ListenerProfileRules.validateVoiceMetadata("audio/mpeg", ListenerProfileRules.MAX_VOICE_BYTES + 1, 15))
                .hasMessage("VOICE_SIZE_EXCEEDED");
        assertThatThrownBy(() -> ListenerProfileRules.validateVoiceMetadata("audio/mpeg", 1024L, 61))
                .hasMessage("VOICE_DURATION_EXCEEDED");

        assertThatCode(() -> ListenerProfileRules.validateRate(500L, 60_000)).doesNotThrowAnyException();
        assertThatThrownBy(() -> ListenerProfileRules.validateRate(-1L, 60_000)).hasMessage("NEGATIVE_RATE_FORBIDDEN");
    }
}
