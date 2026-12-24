package com.conversationmarketplace.listenerprofiles.infrastructure;

import com.conversationmarketplace.listenerprofiles.contracts.VoiceStoragePort;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

/** Non-production local voice storage/scanner adapter; never loaded under prod profile. */
@Component
@Profile("!prod")
class LocalDevVoiceStorageAdapter implements VoiceStoragePort {
    private final Clock clock = Clock.systemUTC();

    @Override
    public UploadAuthorization authorizeUpload(UUID userId, UUID applicationId, String mimeType, long maxBytes) {
        String objectKey = "quarantine/voice-intros/" + userId + "/" + applicationId + "/" + UUID.randomUUID();
        String uploadUrl = "https://dev-voice-storage.local/upload/" + objectKey;
        return new UploadAuthorization(objectKey, uploadUrl, clock.instant().plus(Duration.ofMinutes(15)));
    }

    @Override
    public ScanOutcome scanQuarantinedObject(String objectKey, String mimeType, long bytes, String checksum) {
        if (objectKey == null || objectKey.contains("..") || !objectKey.startsWith("quarantine/voice-intros/")) {
            return ScanOutcome.REJECTED;
        }
        if (checksum != null && checksum.startsWith("quarantine:")) {
            return ScanOutcome.QUARANTINED;
        }
        if (checksum != null && checksum.startsWith("infected:")) {
            return ScanOutcome.REJECTED;
        }
        return ScanOutcome.CLEAN;
    }
}
