package com.conversationmarketplace.identity.application;

import com.conversationmarketplace.administration.contracts.RoleAuthorizationContract;
import com.conversationmarketplace.identity.contracts.OtpPurpose;
import com.conversationmarketplace.identity.contracts.SmsSender;
import com.conversationmarketplace.identity.infrastructure.*;
import com.conversationmarketplace.platform.contracts.*;
import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {
    private static final Duration OTP_TTL = Duration.ofMinutes(5);
    private static final Duration REFRESH_TTL = Duration.ofDays(30);
    private static final int OTP_MAX_ATTEMPTS = 5;

    private final OtpChallengeJpaRepository otpRepository;
    private final AuthSessionJpaRepository sessionRepository;
    private final RefreshTokenJpaRepository refreshRepository;
    private final UserAccountContract userAccountContract;
    private final RoleAuthorizationContract roleAuthorizationContract;
    private final SensitiveDataProtector dataProtector;
    private final RedisOtpRateLimiter otpRateLimiter;
    private final SmsSender smsSender;
    private final JwtCodec jwtCodec;
    private final EventOutbox outbox;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Clock clock = Clock.systemUTC();

    public AuthService(
            OtpChallengeJpaRepository otpRepository,
            AuthSessionJpaRepository sessionRepository,
            RefreshTokenJpaRepository refreshRepository,
            UserAccountContract userAccountContract,
            RoleAuthorizationContract roleAuthorizationContract,
            SensitiveDataProtector dataProtector,
            RedisOtpRateLimiter otpRateLimiter,
            SmsSender smsSender,
            JwtCodec jwtCodec,
            EventOutbox outbox) {
        this.otpRepository = otpRepository;
        this.sessionRepository = sessionRepository;
        this.refreshRepository = refreshRepository;
        this.userAccountContract = userAccountContract;
        this.roleAuthorizationContract = roleAuthorizationContract;
        this.dataProtector = dataProtector;
        this.otpRateLimiter = otpRateLimiter;
        this.smsSender = smsSender;
        this.jwtCodec = jwtCodec;
        this.outbox = outbox;
    }

    @Transactional
    public IdentityViews.OtpRequestResult requestOtp(String rawPhone, OtpPurpose purpose) {
        String normalized = dataProtector.normalizeE164(rawPhone);
        String phoneDigest = dataProtector.lookupDigest(normalized);
        otpRateLimiter.checkAndRecord(phoneDigest);

        String code = String.format(Locale.ROOT, "%06d", secureRandom.nextInt(1_000_000));
        Instant now = clock.instant();
        Instant expiresAt = now.plus(OTP_TTL);
        OtpChallengeEntity challenge = otpRepository.save(new OtpChallengeEntity(
                UUID.randomUUID(),
                phoneDigest,
                purpose,
                dataProtector.hashSecret(purpose.name() + ":" + code),
                expiresAt,
                OTP_MAX_ATTEMPTS,
                now));
        smsSender.sendOtp(normalized, code, purpose);
        return new IdentityViews.OtpRequestResult(challenge.getId(), "SENT", expiresAt);
    }

    @Transactional(noRollbackFor = ApiProblemException.class)
    public IdentityViews.AuthTokenResult verifyOtp(UUID challengeId, String rawPhone, String code, String deviceRef) {
        String normalized = dataProtector.normalizeE164(rawPhone);
        String phoneDigest = dataProtector.lookupDigest(normalized);
        OtpChallengeEntity challenge = otpRepository.findByIdForUpdate(challengeId)
                .orElseThrow(() -> new ApiProblemException(401, "INVALID_OTP", "Invalid or expired OTP challenge."));

        Instant now = clock.instant();
        if (challenge.getPurpose() == OtpPurpose.DELETION_VERIFY) {
            throw new ApiProblemException(401, "INVALID_OTP", "OTP challenge is not valid for authentication.");
        }
        if (challenge.getConsumedAt() != null || !challenge.getPhoneLookupDigest().equals(phoneDigest)) {
            throw new ApiProblemException(401, "INVALID_OTP", "Invalid or expired OTP challenge.");
        }
        if (now.isAfter(challenge.getExpiresAt())) {
            throw new ApiProblemException(401, "OTP_EXPIRED", "OTP challenge has expired.");
        }
        if (challenge.getAttempts() >= challenge.getMaxAttempts()) {
            throw new ApiProblemException(429, "OTP_ATTEMPTS_EXCEEDED", "Maximum OTP verification attempts exceeded.");
        }

        String expectedDigest = challenge.getChallengeDigest();
        String actualDigest = dataProtector.hashSecret(challenge.getPurpose().name() + ":" + code);
        if (!dataProtector.constantTimeEquals(expectedDigest, actualDigest)) {
            challenge.incrementAttempts();
            otpRepository.save(challenge);
            throw new ApiProblemException(401, "INVALID_OTP", "Invalid or expired OTP challenge.");
        }

        challenge.setConsumedAt(now);
        otpRepository.save(challenge);

        UserSnapshot user = userAccountContract.findOrCreateOnboardingUser(normalized);
        if (user.accountState() == AccountState.SUSPENDED
                || user.accountState() == AccountState.PENDING_DELETION
                || user.accountState() == AccountState.DELETED) {
            throw new ApiProblemException(403, "ACCOUNT_UNAVAILABLE", "Account is not eligible to sign in.");
        }
        if (challenge.getPurpose() == OtpPurpose.ADMIN_LOGIN && !roleAuthorizationContract.hasStaffRole(user.id())) {
            throw new ApiProblemException(403, "STAFF_ROLE_REQUIRED", "Staff role is required for admin login.");
        }

        String scope = resolveScope(user);
        AuthSessionEntity session = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), user.id(), sanitizeDeviceRef(deviceRef), user.eligibilityVersion(), now));

        String rawRefreshToken = generateOpaqueToken();
        refreshRepository.save(new RefreshTokenEntity(
                UUID.randomUUID(),
                session.getId(),
                UUID.randomUUID(),
                dataProtector.hashSecret(rawRefreshToken),
                null,
                now.plus(REFRESH_TTL),
                now));

        String accessToken = jwtCodec.issueAccessToken(
                user.id(), session.getId(), user.eligibilityVersion(), scope, false);
        return new IdentityViews.AuthTokenResult(
                accessToken, rawRefreshToken, scope, session.getId(), user.id(), false);
    }

    @Transactional(noRollbackFor = ApiProblemException.class)
    public IdentityViews.AuthTokenResult refresh(String rawRefreshToken) {
        String digest = dataProtector.hashSecret(rawRefreshToken);
        RefreshTokenEntity token = refreshRepository.findByTokenDigestForUpdate(digest)
                .orElseThrow(() -> new ApiProblemException(401, "INVALID_REFRESH_TOKEN", "Refresh token is invalid."));

        Instant now = clock.instant();
        if (token.getUsedAt() != null || token.getRevokedAt() != null) {
            // Replay / reuse detected: revoke entire family and auth session immediately.
            refreshRepository.revokeFamily(token.getFamilyId(), now);
            sessionRepository.findById(token.getAuthSessionId()).ifPresent(session -> {
                if (!session.isRevoked()) {
                    session.setRevokedAt(now);
                    sessionRepository.save(session);
                }
            });
            outbox.append(new OutboxEvent(
                    UUID.randomUUID(),
                    "auth_session",
                    token.getAuthSessionId(),
                    "auth.refresh_reuse_detected",
                    "{\"familyId\":\"" + token.getFamilyId() + "\"}",
                    now));
            throw new ApiProblemException(401, "REFRESH_TOKEN_REUSE_DETECTED", "Session revoked due to token reuse.");
        }

        if (now.isAfter(token.getExpiresAt())) {
            throw new ApiProblemException(401, "REFRESH_TOKEN_EXPIRED", "Refresh token has expired.");
        }

        AuthSessionEntity session = sessionRepository.findById(token.getAuthSessionId())
                .orElseThrow(() -> new ApiProblemException(401, "SESSION_REVOKED", "Session is no longer active."));
        if (session.isRevoked()) {
            throw new ApiProblemException(401, "SESSION_REVOKED", "Session is no longer active.");
        }

        UserSnapshot user = userAccountContract.findById(session.getUserId())
                .orElseThrow(() -> new ApiProblemException(401, "SESSION_REVOKED", "Account is not active."));
        if (user.accountState() == AccountState.SUSPENDED
                || user.accountState() == AccountState.PENDING_DELETION
                || user.accountState() == AccountState.DELETED) {
            session.setRevokedAt(now);
            sessionRepository.save(session);
            throw new ApiProblemException(401, "SESSION_REVOKED", "Account is no longer active.");
        }

        token.setUsedAt(now);
        refreshRepository.save(token);

        session.setLastSeenAt(now);
        sessionRepository.save(session);

        String nextRawRefresh = generateOpaqueToken();
        refreshRepository.save(new RefreshTokenEntity(
                UUID.randomUUID(),
                session.getId(),
                token.getFamilyId(),
                dataProtector.hashSecret(nextRawRefresh),
                token.getId(),
                now.plus(REFRESH_TTL),
                now));

        String scope = resolveScope(user);
        String accessToken = jwtCodec.issueAccessToken(
                user.id(), session.getId(), user.eligibilityVersion(), scope, false);
        return new IdentityViews.AuthTokenResult(
                accessToken, nextRawRefresh, scope, session.getId(), user.id(), false);
    }

    @Transactional
    public void logout(UUID userId, UUID sessionId) {
        Instant now = clock.instant();
        sessionRepository.findByIdAndUserId(sessionId, userId).ifPresent(session -> {
            if (!session.isRevoked()) {
                session.setRevokedAt(now);
                sessionRepository.save(session);
            }
            refreshRepository.revokeSessionTokens(session.getId(), now);
        });
    }

    @Transactional
    public void logoutAll(UUID userId) {
        Instant now = clock.instant();
        for (AuthSessionEntity session : sessionRepository.findByUserIdAndRevokedAtIsNull(userId)) {
            session.setRevokedAt(now);
            sessionRepository.save(session);
            refreshRepository.revokeSessionTokens(session.getId(), now);
        }
        userAccountContract.incrementEligibilityVersion(userId);
    }

    @Transactional(readOnly = true)
    public List<IdentityViews.AuthSessionView> listSessions(UUID userId) {
        return sessionRepository.findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(userId).stream()
                .map(s -> new IdentityViews.AuthSessionView(
                        s.getId(), s.getDeviceRef(), s.getCreatedAt(), s.getLastSeenAt(), s.isRevoked()))
                .toList();
    }

    @Transactional
    public void revokeSession(UUID userId, UUID sessionId) {
        AuthSessionEntity session = sessionRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Auth session not found."));
        if (!session.isRevoked()) {
            Instant now = clock.instant();
            session.setRevokedAt(now);
            sessionRepository.save(session);
            refreshRepository.revokeSessionTokens(session.getId(), now);
        }
    }

    @Transactional
    public void revokeAllSessionsOnAccountRestriction(UUID userId, Instant now) {
        for (AuthSessionEntity session : sessionRepository.findByUserIdAndRevokedAtIsNull(userId)) {
            session.setRevokedAt(now);
            sessionRepository.save(session);
            refreshRepository.revokeSessionTokens(session.getId(), now);
        }
    }

    private String resolveScope(UserSnapshot user) {
        if (user.isMarketplaceEligible()) {
            roleAuthorizationContract.assignDefaultCustomerRole(user.id());
            return AuthenticatedPrincipal.SCOPE_MARKETPLACE;
        }
        return AuthenticatedPrincipal.SCOPE_ONBOARDING;
    }

    private String generateOpaqueToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sanitizeDeviceRef(String deviceRef) {
        if (deviceRef == null || deviceRef.isBlank()) {
            return "unknown-device";
        }
        return deviceRef.trim().substring(0, Math.min(deviceRef.trim().length(), 128));
    }
}
