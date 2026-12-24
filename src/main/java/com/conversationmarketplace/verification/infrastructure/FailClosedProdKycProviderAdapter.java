package com.conversationmarketplace.verification.infrastructure;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.verification.contracts.KycProviderPort;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Fail-closed production placeholder until a reviewed managed KYC provider adapter is integrated. */
@Component
@Profile("prod")
class FailClosedProdKycProviderAdapter implements KycProviderPort {
    @Override
    public String providerName() {
        return "unconfigured-prod-kyc";
    }

    @Override
    public HostedVerificationSession createHostedSession(UUID userId, UUID applicationId) {
        throw new ApiProblemException(503, "KYC_PROVIDER_UNCONFIGURED", "KYC provider integration is not configured.");
    }

    @Override
    public boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
        return false;
    }
}
