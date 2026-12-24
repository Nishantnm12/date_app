package com.conversationmarketplace.listenerprofiles.infrastructure;

import com.conversationmarketplace.listenerprofiles.contracts.VoiceStoragePort;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Fail-closed production placeholder until a reviewed private object storage & malware scanner is configured. */
@Component
@Profile("prod")
class FailClosedProdVoiceStorageAdapter implements VoiceStoragePort {
    @Override
    public UploadAuthorization authorizeUpload(UUID userId, UUID applicationId, String mimeType, long maxBytes) {
        throw new ApiProblemException(503, "VOICE_STORAGE_UNCONFIGURED", "Private voice storage is not configured.");
    }

    @Override
    public ScanOutcome scanQuarantinedObject(String objectKey, String mimeType, long bytes, String checksum) {
        return ScanOutcome.QUARANTINED;
    }
}
