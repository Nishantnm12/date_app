package com.conversationmarketplace.rtc;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.rtc.contracts.RtcContract;
import com.conversationmarketplace.rtc.infrastructure.LocalDevRtcProviderAdapter;
import com.conversationmarketplace.users.application.UserAccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class M6RtcIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired RtcContract rtcContract;
    @Autowired LocalDevRtcProviderAdapter devRtcAdapter;
    @Autowired UserAccountService userAccountService;

    @Test
    void audioOnlyRoomTokensSignatureVerificationDeduplicationAndRecordingKillSwitch() throws Exception {
        UUID userA = userAccountService.findOrCreateOnboardingUser("+919802000001").id();
        UUID sessionId = UUID.randomUUID();

        var room = rtcContract.provisionAudioOnlyRoom(sessionId, 1L);
        assertThat(room.audioOnly()).isTrue();
        assertThat(room.recordingEnabled()).isFalse();

        var token = rtcContract.mintParticipantToken(sessionId, userA, 1L);
        assertThat(token.audioOnly()).isTrue();
        assertThat(token.videoAllowed()).isFalse();
        assertThat(token.recordingAllowed()).isFalse();
        assertThat(token.transcriptionAllowed()).isFalse();

        // Invalid signature rejected
        String joinBody = "{\"eventId\":\"rtc-evt-1\",\"providerRoomId\":\"" + room.providerRoomId()
                + "\",\"roomEpoch\":1,\"userId\":\"" + userA + "\",\"connectionEpoch\":1,\"eventType\":\"PARTICIPANT_JOINED\",\"occurredAt\":\"" + Instant.now() + "\"}";
        mvc.perform(post("/api/v1/webhooks/rtc/dev-rtc")
                        .header("X-Rtc-Signature", "invalid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(joinBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_SIGNATURE"));

        // Valid join webhook processed once, duplicate ignored
        mvc.perform(post("/api/v1/webhooks/rtc/dev-rtc")
                        .header("X-Rtc-Signature", devRtcAdapter.sign(joinBody))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(joinBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSED"));

        mvc.perform(post("/api/v1/webhooks/rtc/dev-rtc")
                        .header("X-Rtc-Signature", devRtcAdapter.sign(joinBody))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(joinBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DUPLICATE"));

        // Unexpected recording attempt immediately closes room & refuses new tokens
        String recBody = "{\"eventId\":\"rtc-evt-rec\",\"providerRoomId\":\"" + room.providerRoomId()
                + "\",\"roomEpoch\":1,\"userId\":\"" + userA + "\",\"connectionEpoch\":1,\"eventType\":\"RECORDING_ATTEMPTED\",\"occurredAt\":\"" + Instant.now() + "\"}";
        mvc.perform(post("/api/v1/webhooks/rtc/dev-rtc")
                        .header("X-Rtc-Signature", devRtcAdapter.sign(recBody))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECORDING_BLOCKED_ROOM_CLOSED"));

        assertThatThrownBy(() -> rtcContract.mintParticipantToken(sessionId, userA, 1L))
                .isInstanceOf(RuntimeException.class);
    }
}
