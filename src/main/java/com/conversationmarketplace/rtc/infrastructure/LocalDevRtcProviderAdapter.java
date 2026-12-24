package com.conversationmarketplace.rtc.infrastructure;

import com.conversationmarketplace.rtc.contracts.RtcProviderPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/** Non-production local/test RTC provider adapter; strictly excluded from prod profile. */
@Component
@Profile("!prod")
public class LocalDevRtcProviderAdapter implements RtcProviderPort {
    public static final String PROVIDER_NAME = "dev-rtc";
    private final byte[] webhookSecret;

    public LocalDevRtcProviderAdapter(
            @Value("${marketplace.rtc.dev-webhook-secret:local-dev-only-rtc-webhook-secret}") String secret) {
        this.webhookSecret = secret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public String providerName() {
        return PROVIDER_NAME;
    }

    @Override
    public String createAudioOnlyRoom(UUID sessionId, long epoch) {
        return "devroom_" + sessionId + "_e" + epoch;
    }

    @Override
    public String mintAudioOnlyToken(String providerRoomId, UUID userId, long epoch, Instant expiresAt) {
        String raw = providerRoomId + ":" + userId + ":" + epoch + ":audio_only:" + expiresAt.getEpochSecond();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void closeProviderRoom(String providerRoomId, long epoch) {
        // No-op in local dev stub.
    }

    @Override
    public boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
        if (rawBody == null || signatureHeader == null || signatureHeader.isBlank()) {
            return false;
        }
        String expected = sign(rawBody);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signatureHeader.trim().getBytes(StandardCharsets.UTF_8));
    }

    public String sign(String rawBody) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC calculation failed", exception);
        }
    }
}
