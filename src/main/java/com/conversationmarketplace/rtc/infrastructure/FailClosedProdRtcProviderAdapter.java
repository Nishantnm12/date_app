package com.conversationmarketplace.rtc.infrastructure;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.rtc.contracts.RtcProviderPort;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/** Fail-closed production placeholder until an approved managed RTC provider adapter is wired. */
@Component
@Profile("prod")
class FailClosedProdRtcProviderAdapter implements RtcProviderPort {
    @Override
    public String providerName() {
        return "unconfigured-prod-rtc";
    }

    @Override
    public String createAudioOnlyRoom(UUID sessionId, long epoch) {
        throw new ApiProblemException(503, "RTC_PROVIDER_UNCONFIGURED", "Managed RTC provider is not configured.");
    }

    @Override
    public String mintAudioOnlyToken(String providerRoomId, UUID userId, long epoch, Instant expiresAt) {
        throw new ApiProblemException(503, "RTC_PROVIDER_UNCONFIGURED", "Managed RTC provider is not configured.");
    }

    @Override
    public void closeProviderRoom(String providerRoomId, long epoch) {
        throw new ApiProblemException(503, "RTC_PROVIDER_UNCONFIGURED", "Managed RTC provider is not configured.");
    }

    @Override
    public boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
        return false;
    }
}
