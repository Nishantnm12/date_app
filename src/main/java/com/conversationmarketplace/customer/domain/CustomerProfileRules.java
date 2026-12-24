package com.conversationmarketplace.customer.domain;

import java.util.UUID;
import java.util.regex.Pattern;

/** Pure domain rules for customer pseudonymous profiles, spending limits, and repeat-listener choices. */
public final class CustomerProfileRules {
    private static final Pattern PHONE_LIKE = Pattern.compile(".*(?:\\+?\\d[\\s\\-()]*){7,}.*");
    private static final Pattern HANDLE_OR_EMAIL = Pattern.compile(".*(@|https?://|www\\.).*", Pattern.CASE_INSENSITIVE);

    private CustomerProfileRules() {
    }

    public static String validatePseudonym(String rawDisplayName) {
        if (rawDisplayName == null || rawDisplayName.isBlank()) {
            throw new IllegalArgumentException("DISPLAY_NAME_REQUIRED");
        }
        String trimmed = rawDisplayName.trim();
        if (trimmed.length() < 2 || trimmed.length() > 80) {
            throw new IllegalArgumentException("DISPLAY_NAME_LENGTH_INVALID");
        }
        if (PHONE_LIKE.matcher(trimmed).matches() || HANDLE_OR_EMAIL.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("CONTACT_EXCHANGE_PROHIBITED");
        }
        return trimmed;
    }

    public static void validateSpendLimits(Long dailyPaise, Long weeklyPaise) {
        if (dailyPaise != null && dailyPaise < 0) {
            throw new IllegalArgumentException("NEGATIVE_SPEND_LIMIT");
        }
        if (weeklyPaise != null && weeklyPaise < 0) {
            throw new IllegalArgumentException("NEGATIVE_SPEND_LIMIT");
        }
        if (dailyPaise != null && weeklyPaise != null && weeklyPaise < dailyPaise) {
            throw new IllegalArgumentException("WEEKLY_LIMIT_BELOW_DAILY");
        }
    }

    public static void validateRepeatListener(UUID customerId, UUID listenerId) {
        if (customerId.equals(listenerId)) {
            throw new IllegalArgumentException("SELF_REPEAT_LISTENER_FORBIDDEN");
        }
    }
}
