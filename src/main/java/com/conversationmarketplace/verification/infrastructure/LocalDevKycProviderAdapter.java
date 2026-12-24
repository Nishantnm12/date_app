package com.conversationmarketplace.verification.infrastructure;

import com.conversationmarketplace.verification.contracts.KycProviderPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

/** Non-production local/test KYC provider adapter; never loaded under the prod profile. */
@Component
@Profile("!prod")
public class LocalDevKycProviderAdapter implements KycProviderPort {
    public static final String PROVIDER_NAME = "dev-kyc";
    private final byte[] webhookSecret;

    public LocalDevKycProviderAdapter(
            @Value("${marketplace.kyc.dev-webhook-secret:local-dev-only-kyc-webhook-secret}") String secret) {
        this.webhookSecret = secret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public String providerName() {
        return PROVIDER_NAME;
    }

    @Override
    public HostedVerificationSession createHostedSession(UUID userId, UUID applicationId) {
        String ref = "devkyc_" + UUID.randomUUID();
        String url = "https://dev-kyc.local/sessions/" + ref;
        return new HostedVerificationSession(ref, url);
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
