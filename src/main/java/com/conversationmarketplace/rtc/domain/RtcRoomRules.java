package com.conversationmarketplace.rtc.domain;

import java.time.Instant;

/** Pure domain invariants for audio-only, zero-recording, epoch-bound RTC rooms and tokens. */
public final class RtcRoomRules {
    private RtcRoomRules() {
    }

    public static void assertAudioOnlyNoRecording(boolean audioOnly, boolean recordingEnabled) {
        if (!audioOnly || recordingEnabled) {
            throw new IllegalArgumentException("RTC_RECORDING_OR_VIDEO_FORBIDDEN");
        }
    }

    public static boolean canMintToken(String roomStatus, long roomEpoch, long requestedEpoch) {
        return "PROVISIONED".equals(roomStatus) && roomEpoch == requestedEpoch;
    }

    public static boolean isValidConnectionWindow(Instant joinedAt, Instant leftAt) {
        return joinedAt != null && (leftAt == null || !leftAt.isBefore(joinedAt));
    }
}
