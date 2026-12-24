package com.conversationmarketplace.identity.application;

import com.conversationmarketplace.administration.contracts.RoleAuthorizationContract;
import com.conversationmarketplace.identity.domain.TotpVerifier;
import com.conversationmarketplace.identity.infrastructure.*;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SensitiveDataProtector;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class MfaService {
    private static final Duration CHALLENGE_TTL = Duration.ofMinutes(2);
    private static final int MAX_MFA_ATTEMPTS = 5;

    private final MfaCredentialJpaRepository credentialRepository;
    private final MfaChallengeJpaRepository challengeRepository;
    private final AuthSessionJpaRepository sessionRepository;
    private final RoleAuthorizationContract roleAuthorizationContract;
    private final UserAccountContract userAccountContract;
    private final SensitiveDataProtector dataProtector;
    private final JwtCodec jwtCodec;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Clock clock = Clock.systemUTC();

    public MfaService(
            MfaCredentialJpaRepository credentialRepository,
            MfaChallengeJpaRepository challengeRepository,
            AuthSessionJpaRepository sessionRepository,
            RoleAuthorizationContract roleAuthorizationContract,
            UserAccountContract userAccountContract,
            SensitiveDataProtector dataProtector,
            JwtCodec jwtCodec) {
        this.credentialRepository = credentialRepository;
        this.challengeRepository = challengeRepository;
        this.sessionRepository = sessionRepository;
        this.roleAuthorizationContract = roleAuthorizationContract;
        this.userAccountContract = userAccountContract;
        this.dataProtector = dataProtector;
        this.jwtCodec = jwtCodec;
    }

    @Transactional
    public IdentityViews.MfaEnrollmentView enrollTotp(UUID userId, String label) {
        if (!roleAuthorizationContract.hasStaffRole(userId)) {
            throw new ApiProblemException(403, "STAFF_ROLE_REQUIRED", "MFA enrollment is restricted to staff accounts.");
        }
        byte[] rawSecret = new byte[20];
        secureRandom.nextBytes(rawSecret);
        String base32Secret = TotpVerifier.encodeBase32(rawSecret);
        String encrypted = dataProtector.encrypt(base32Secret);
        UUID id = UUID.randomUUID();
        String ref = (label == null || label.isBlank()) ? "staff-totp" : label.trim();
        credentialRepository.save(new MfaCredentialEntity(
                id, userId, MfaCredentialEntity.TYPE_TOTP, ref, encrypted, clock.instant()));
        String uri = "otpauth://totp/ConversationMarketplace:" + userId + "?secret=" + base32Secret + "&issuer=ConversationMarketplace";
        return new IdentityViews.MfaEnrollmentView(id, MfaCredentialEntity.TYPE_TOTP, base32Secret, uri);
    }

    @Transactional
    public void confirmEnrollment(UUID userId, UUID credentialId, String totpCode) {
        MfaCredentialEntity cred = credentialRepository.findByIdAndUserId(credentialId, userId)
                .orElseThrow(() -> new ApiProblemException(404, "MFA_CREDENTIAL_NOT_FOUND", "MFA credential not found."));
        if (cred.getRevokedAt() != null) {
            throw new ApiProblemException(409, "MFA_CREDENTIAL_REVOKED", "MFA credential was revoked.");
        }
        String base32Secret = dataProtector.decrypt(cred.getEncryptedSecret());
        if (!TotpVerifier.verifyCode(base32Secret, totpCode, clock.instant())) {
            throw new ApiProblemException(401, "INVALID_MFA_CODE", "Invalid MFA verification code.");
        }
        cred.setVerified(true);
        credentialRepository.save(cred);
    }

    @Transactional
    public void revokeEnrollment(UUID userId, UUID credentialId) {
        MfaCredentialEntity cred = credentialRepository.findByIdAndUserId(credentialId, userId)
                .orElseThrow(() -> new ApiProblemException(404, "MFA_CREDENTIAL_NOT_FOUND", "MFA credential not found."));
        if (cred.getRevokedAt() == null) {
            cred.setRevokedAt(clock.instant());
            credentialRepository.save(cred);
        }
    }

    @Transactional
    public IdentityViews.MfaChallengeView createChallenge(UUID userId, UUID authSessionId) {
        if (!roleAuthorizationContract.hasStaffRole(userId)) {
            throw new ApiProblemException(403, "STAFF_ROLE_REQUIRED", "Staff role is required for MFA challenge.");
        }
        List<MfaCredentialEntity> creds = credentialRepository.findByUserIdAndVerifiedTrueAndRevokedAtIsNull(userId);
        if (creds.isEmpty()) {
            throw new ApiProblemException(409, "MFA_NOT_ENROLLED", "Staff account has no verified MFA credential.");
        }
        Instant now = clock.instant();
        Instant expiresAt = now.plus(CHALLENGE_TTL);
        MfaChallengeEntity challenge = challengeRepository.save(new MfaChallengeEntity(
                UUID.randomUUID(),
                userId,
                authSessionId,
                dataProtector.hashSecret(UUID.randomUUID().toString()),
                expiresAt,
                now));
        return new IdentityViews.MfaChallengeView(challenge.getId(), expiresAt);
    }

    @Transactional(noRollbackFor = ApiProblemException.class)
    public IdentityViews.AuthTokenResult verifyChallenge(
            UUID userId,
            UUID authSessionId,
            UUID challengeId,
            String totpCode) {
        MfaChallengeEntity challenge = challengeRepository.findByIdAndUserIdForUpdate(challengeId, userId)
                .orElseThrow(() -> new ApiProblemException(401, "INVALID_MFA_CHALLENGE", "Invalid MFA challenge."));
        Instant now = clock.instant();
        if (challenge.getConsumedAt() != null || now.isAfter(challenge.getExpiresAt())
                || !challenge.getAuthSessionId().equals(authSessionId)) {
            throw new ApiProblemException(401, "INVALID_MFA_CHALLENGE", "MFA challenge is invalid or expired.");
        }
        if (challenge.getAttempts() >= MAX_MFA_ATTEMPTS) {
            throw new ApiProblemException(429, "MFA_ATTEMPTS_EXCEEDED", "Maximum MFA verification attempts exceeded.");
        }
        AuthSessionEntity session = sessionRepository.findByIdAndUserId(authSessionId, userId)
                .filter(s -> !s.isRevoked())
                .orElseThrow(() -> new ApiProblemException(401, "SESSION_REVOKED", "Session is no longer active."));
        List<MfaCredentialEntity> creds = credentialRepository.findByUserIdAndVerifiedTrueAndRevokedAtIsNull(userId);
        boolean matched = creds.stream().anyMatch(c ->
                TotpVerifier.verifyCode(dataProtector.decrypt(c.getEncryptedSecret()), totpCode, now));
        if (!matched) {
            challenge.incrementAttempts();
            challengeRepository.save(challenge);
            throw new ApiProblemException(401, "INVALID_MFA_CODE", "Invalid MFA verification code.");
        }
        challenge.setConsumedAt(now);
        challengeRepository.save(challenge);

        UserSnapshot user = userAccountContract.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (!user.isMarketplaceEligible()) {
            throw new ApiProblemException(403, "ACCOUNT_UNAVAILABLE", "Account is not eligible for staff authentication.");
        }
        String staffToken = jwtCodec.issueAccessToken(
                user.id(), session.getId(), user.eligibilityVersion(), AuthenticatedPrincipal.SCOPE_STAFF, true);
        return new IdentityViews.AuthTokenResult(
                staffToken, null, AuthenticatedPrincipal.SCOPE_STAFF, authSessionId, user.id(), true);
    }
}
