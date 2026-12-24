package com.conversationmarketplace.verification.contracts;

import java.util.UUID;

/** SPI port for hosted KYC/age verification providers; dev adapters are strictly non-prod. */
public interface KycProviderPort {
    String providerName();

    HostedVerificationSession createHostedSession(UUID userId, UUID applicationId);

    boolean verifyWebhookSignature(String rawBody, String signatureHeader);

    record HostedVerificationSession(String providerReference, String hostedSessionUrl) {
    }
}
