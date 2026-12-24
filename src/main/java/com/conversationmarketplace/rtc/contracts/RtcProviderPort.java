package com.conversationmarketplace.rtc.contracts;

import java.time.Instant;
import java.util.UUID;

/** SPI port for managed RTC providers; dev adapters are strictly non-prod. */
public interface RtcProviderPort {
    String providerName();

    String createAudioOnlyRoom(UUID sessionId, long epoch);

    String mintAudioOnlyToken(String providerRoomId, UUID userId, long epoch, Instant expiresAt);

    void closeProviderRoom(String providerRoomId, long epoch);

    boolean verifyWebhookSignature(String rawBody, String signatureHeader);
}
