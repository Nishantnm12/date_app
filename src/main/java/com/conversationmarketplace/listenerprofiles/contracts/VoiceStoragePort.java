package com.conversationmarketplace.listenerprofiles.contracts;

import java.time.Instant;
import java.util.UUID;

/** Port for scoped private voice introduction upload authorization and malware/quarantine scanning. */
public interface VoiceStoragePort {
    UploadAuthorization authorizeUpload(UUID userId, UUID applicationId, String mimeType, long maxBytes);

    ScanOutcome scanQuarantinedObject(String objectKey, String mimeType, long bytes, String checksum);

    record UploadAuthorization(String objectKey, String uploadUrl, Instant expiresAt) {
    }

    enum ScanOutcome {
        CLEAN,
        QUARANTINED,
        REJECTED
    }
}
