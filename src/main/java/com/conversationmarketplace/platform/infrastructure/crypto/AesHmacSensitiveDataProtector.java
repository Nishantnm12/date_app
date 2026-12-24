package com.conversationmarketplace.platform.infrastructure.crypto;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.SensitiveDataProtector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

@Component
class AesHmacSensitiveDataProtector implements SensitiveDataProtector {
    private static final Pattern E164_PATTERN = Pattern.compile("^\\+[1-9]\\d{6,14}$");
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private final byte[] hmacKey;
    private final byte[] encryptionKey;
    private final int keyVersion;
    private final SecureRandom secureRandom = new SecureRandom();

    AesHmacSensitiveDataProtector(
            @Value("${marketplace.security.crypto.hmac-key:}") String hmacKeyBase64,
            @Value("${marketplace.security.crypto.encryption-key:}") String encryptionKeyBase64,
            @Value("${marketplace.security.crypto.key-version:1}") int keyVersion,
            Environment environment) {
        boolean isProd = environment.acceptsProfiles(Profiles.of("prod"));
        if (hmacKeyBase64 == null || hmacKeyBase64.isBlank()) {
            if (isProd) {
                throw new IllegalStateException("Production requires marketplace.security.crypto.hmac-key");
            }
            this.hmacKey = sha256("local-dev-only-hmac-key-do-not-use-in-prod".getBytes(StandardCharsets.UTF_8));
        } else {
            this.hmacKey = Base64.getDecoder().decode(hmacKeyBase64);
        }
        if (encryptionKeyBase64 == null || encryptionKeyBase64.isBlank()) {
            if (isProd) {
                throw new IllegalStateException("Production requires marketplace.security.crypto.encryption-key");
            }
            this.encryptionKey = sha256("local-dev-only-aes-key-do-not-use-in-prod".getBytes(StandardCharsets.UTF_8));
        } else {
            byte[] decoded = Base64.getDecoder().decode(encryptionKeyBase64);
            if (decoded.length != 32) {
                throw new IllegalStateException("AES-256 encryption key must be 32 bytes");
            }
            this.encryptionKey = decoded;
        }
        this.keyVersion = keyVersion;
    }

    @Override
    public String normalizeE164(String rawPhone) {
        if (rawPhone == null) {
            throw new ApiProblemException(400, "INVALID_PHONE", "Phone number must be a valid E.164 number.");
        }
        String compact = rawPhone.replaceAll("[\\s\\-()]", "");
        if (!E164_PATTERN.matcher(compact).matches()) {
            throw new ApiProblemException(400, "INVALID_PHONE", "Phone number must be a valid E.164 number.");
        }
        return compact;
    }

    @Override
    public String lookupDigest(String normalizedValue) {
        return hmacHex("lookup:" + normalizedValue);
    }

    @Override
    public String hashSecret(String rawSecret) {
        return hmacHex("secret:" + rawSecret);
    }

    @Override
    public boolean constantTimeEquals(String first, String second) {
        if (first == null || second == null) {
            return false;
        }
        return MessageDigest.isEqual(
                first.getBytes(StandardCharsets.UTF_8),
                second.getBytes(StandardCharsets.UTF_8)
        );
    }

    @Override
    public String encrypt(String plaintext) {
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(encryptionKey, "AES"), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return "v" + keyVersion + ":"
                    + Base64.getEncoder().encodeToString(iv) + ":"
                    + Base64.getEncoder().encodeToString(encrypted);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Encryption failed", exception);
        }
    }

    @Override
    public String decrypt(String ciphertext) {
        try {
            String[] parts = ciphertext.split(":", 3);
            if (parts.length != 3) {
                throw new IllegalArgumentException("Malformed ciphertext");
            }
            byte[] iv = Base64.getDecoder().decode(parts[1]);
            byte[] encrypted = Base64.getDecoder().decode(parts[2]);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(encryptionKey, "AES"), new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Decryption failed", exception);
        }
    }

    @Override
    public int currentKeyVersion() {
        return keyVersion;
    }

    private String hmacHex(String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKey, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC calculation failed", exception);
        }
    }

    private static byte[] sha256(byte[] input) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(input);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }
}
