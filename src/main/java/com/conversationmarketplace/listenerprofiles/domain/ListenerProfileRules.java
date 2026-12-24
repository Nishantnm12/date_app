package com.conversationmarketplace.listenerprofiles.domain;

import java.util.Set;
import java.util.regex.Pattern;

/** Pure domain rules for listener profiles, voice introduction safety, and rate configurations. */
public final class ListenerProfileRules {
    private static final Set<String> ALLOWED_VOICE_MIMES = Set.of(
            "audio/mpeg", "audio/mp4", "audio/aac", "audio/wav", "audio/ogg"
    );
    public static final long MAX_VOICE_BYTES = 5L * 1024L * 1024L;
    public static final int MAX_VOICE_DURATION_SECONDS = 60;
    private static final Pattern PHONE_LIKE = Pattern.compile(".*(?:\\+?\\d[\\s\\-()]*){7,}.*");
    private static final Pattern CONTACT_OR_URL = Pattern.compile(".*(@|https?://|www\\.|whatsapp|telegram|instagram).*", Pattern.CASE_INSENSITIVE);

    private ListenerProfileRules() {
    }

    public static String validateSafeText(String raw, int minLen, int maxLen, String fieldCode) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(fieldCode + "_REQUIRED");
        }
        String trimmed = raw.trim();
        if (trimmed.length() < minLen || trimmed.length() > maxLen) {
            throw new IllegalArgumentException(fieldCode + "_LENGTH_INVALID");
        }
        if (PHONE_LIKE.matcher(trimmed).matches() || CONTACT_OR_URL.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("CONTACT_EXCHANGE_PROHIBITED");
        }
        return trimmed;
    }

    public static void validateVoiceMetadata(String mime, long bytes, int durationSeconds) {
        if (mime == null || !ALLOWED_VOICE_MIMES.contains(mime.trim().toLowerCase())) {
            throw new IllegalArgumentException("UNSUPPORTED_VOICE_MIME");
        }
        if (bytes <= 0 || bytes > MAX_VOICE_BYTES) {
            throw new IllegalArgumentException("VOICE_SIZE_EXCEEDED");
        }
        if (durationSeconds <= 0 || durationSeconds > MAX_VOICE_DURATION_SECONDS) {
            throw new IllegalArgumentException("VOICE_DURATION_EXCEEDED");
        }
    }

    public static void validateRate(long paisePerUnit, int unitMs) {
        if (paisePerUnit < 0) {
            throw new IllegalArgumentException("NEGATIVE_RATE_FORBIDDEN");
        }
        if (unitMs <= 0) {
            throw new IllegalArgumentException("INVALID_RATE_UNIT");
        }
    }
}
