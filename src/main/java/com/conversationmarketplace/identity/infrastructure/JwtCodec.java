package com.conversationmarketplace.identity.infrastructure;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
public class JwtCodec {
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();
    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";

    private final byte[] signingKey;
    private final String issuer;
    private final String audience;
    private final Duration accessTtl;
    private final ObjectMapper objectMapper;
    private final Clock clock = Clock.systemUTC();

    public record TokenClaims(
            UUID userId,
            UUID authSessionId,
            long eligibilityVersion,
            String scope,
            boolean mfaVerified,
            Instant expiresAt
    ) {
    }

    public JwtCodec(
            @Value("${marketplace.security.jwt.signing-key:}") String signingKeyBase64,
            @Value("${marketplace.security.jwt.issuer:conversation-marketplace}") String issuer,
            @Value("${marketplace.security.jwt.audience:conversation-marketplace-api}") String audience,
            @Value("${marketplace.security.jwt.access-ttl-seconds:900}") long accessTtlSeconds,
            ObjectMapper objectMapper,
            Environment environment) {
        if (signingKeyBase64 == null || signingKeyBase64.isBlank()) {
            if (environment.acceptsProfiles(Profiles.of("prod"))) {
                throw new IllegalStateException("Production requires marketplace.security.jwt.signing-key");
            }
            this.signingKey = sha256("local-dev-only-jwt-signing-key-do-not-use-in-prod".getBytes(StandardCharsets.UTF_8));
        } else {
            byte[] decoded = Base64.getDecoder().decode(signingKeyBase64);
            if (decoded.length < 32) {
                throw new IllegalStateException("JWT HS256 signing key must be at least 32 bytes");
            }
            this.signingKey = decoded;
        }
        this.issuer = issuer;
        this.audience = audience;
        this.accessTtl = Duration.ofSeconds(accessTtlSeconds);
        this.objectMapper = objectMapper;
    }

    public String issueAccessToken(
            UUID userId,
            UUID authSessionId,
            long eligibilityVersion,
            String scope,
            boolean mfaVerified) {
        Instant now = clock.instant();
        Instant exp = now.plus(accessTtl);
        try {
            String header = URL_ENCODER.encodeToString(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
            Map<String, Object> claims = Map.ofEntries(
                    Map.entry("iss", issuer),
                    Map.entry("aud", audience),
                    Map.entry("sub", userId.toString()),
                    Map.entry("sid", authSessionId.toString()),
                    Map.entry("ev", eligibilityVersion),
                    Map.entry("scp", scope),
                    Map.entry("mfa", mfaVerified),
                    Map.entry("iat", now.getEpochSecond()),
                    Map.entry("nbf", now.getEpochSecond()),
                    Map.entry("exp", exp.getEpochSecond()),
                    Map.entry("jti", UUID.randomUUID().toString())
            );
            String payload = URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(claims));
            String signingInput = header + "." + payload;
            String signature = URL_ENCODER.encodeToString(hmacSha256(signingInput));
            return signingInput + "." + signature;
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to sign JWT", exception);
        }
    }

    public Optional<TokenClaims> parseAndVerify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return Optional.empty();
        }
        try {
            Map<String, Object> header = objectMapper.readValue(
                    URL_DECODER.decode(parts[0]), new TypeReference<>() {});
            if (!"HS256".equals(header.get("alg"))) {
                return Optional.empty();
            }
            String signingInput = parts[0] + "." + parts[1];
            byte[] expectedSig = hmacSha256(signingInput);
            byte[] actualSig = URL_DECODER.decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSig, actualSig)) {
                return Optional.empty();
            }
            Map<String, Object> claims = objectMapper.readValue(
                    URL_DECODER.decode(parts[1]), new TypeReference<>() {});
            if (!issuer.equals(claims.get("iss")) || !audience.equals(claims.get("aud"))) {
                return Optional.empty();
            }
            Instant now = clock.instant();
            long exp = ((Number) claims.get("exp")).longValue();
            long nbf = ((Number) claims.get("nbf")).longValue();
            if (now.getEpochSecond() >= exp || now.getEpochSecond() < nbf) {
                return Optional.empty();
            }
            UUID userId = UUID.fromString((String) claims.get("sub"));
            UUID sessionId = UUID.fromString((String) claims.get("sid"));
            long ev = ((Number) claims.get("ev")).longValue();
            String scope = (String) claims.get("scp");
            boolean mfa = Boolean.TRUE.equals(claims.get("mfa"));
            return Optional.of(new TokenClaims(userId, sessionId, ev, scope, mfa, Instant.ofEpochSecond(exp)));
        } catch (Exception exception) {
            return Optional.empty();
        }
    }

    private byte[] hmacSha256(String input) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
        return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] sha256(byte[] input) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(input);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }
}
