package com.conversationmarketplace.platform.contracts;

/** Keyed digest and authenticated encryption for private contact and token data. */
public interface SensitiveDataProtector {
    String normalizeE164(String rawPhone);

    String lookupDigest(String normalizedValue);

    String hashSecret(String rawSecret);

    boolean constantTimeEquals(String first, String second);

    String encrypt(String plaintext);

    String decrypt(String ciphertext);

    int currentKeyVersion();
}
