package com.conversationmarketplace.rtc.contracts;

import java.time.Instant;
import java.util.UUID;

/** Cross-module contract for provisioning audio-only rooms, minting scoped tokens, and closing rooms. */
public interface RtcContract {
    record RtcRoomView(
            UUID roomId,
            UUID sessionId,
            String provider,
            String providerRoomId,
            long epoch,
            boolean audioOnly,
            boolean recordingEnabled,
            String status
    ) {
    }

    record RtcTokenView(
            UUID sessionId,
            String providerRoomId,
            long epoch,
            UUID userId,
            String token,
            boolean audioOnly,
            boolean videoAllowed,
            boolean recordingAllowed,
            boolean transcriptionAllowed,
            Instant expiresAt
    ) {
    }

    RtcRoomView provisionAudioOnlyRoom(UUID sessionId, long epoch);

    RtcTokenView mintParticipantToken(UUID sessionId, UUID userId, long epoch);

    void closeRoom(UUID sessionId, long epoch);
}
