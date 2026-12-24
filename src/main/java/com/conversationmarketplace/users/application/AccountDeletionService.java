package com.conversationmarketplace.users.application;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.platform.contracts.SensitiveDataProtector;
import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.UserAccountStateChangedEvent;
import com.conversationmarketplace.users.domain.UserAccountRules;
import com.conversationmarketplace.users.infrastructure.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

@Service
public class AccountDeletionService {
    private static final Duration RETENTION_WINDOW = Duration.ofDays(30);
    private static final Duration PUBLIC_DELETION_COOLDOWN = Duration.ofSeconds(30);

    private final UserJpaRepository userRepository;
    private final UserContactJpaRepository contactRepository;
    private final DeletionRequestJpaRepository deletionRepository;
    private final SensitiveDataProtector dataProtector;
    private final EventOutbox outbox;
    private final ApplicationEventPublisher eventPublisher;
    private final StringRedisTemplate redisTemplate;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Clock clock = Clock.systemUTC();

    public AccountDeletionService(
            UserJpaRepository userRepository,
            UserContactJpaRepository contactRepository,
            DeletionRequestJpaRepository deletionRepository,
            SensitiveDataProtector dataProtector,
            EventOutbox outbox,
            ApplicationEventPublisher eventPublisher,
            StringRedisTemplate redisTemplate) {
        this.userRepository = userRepository;
        this.contactRepository = contactRepository;
        this.deletionRepository = deletionRepository;
        this.dataProtector = dataProtector;
        this.outbox = outbox;
        this.eventPublisher = eventPublisher;
        this.redisTemplate = redisTemplate;
    }

    @Transactional
    public UserViews.DeletionRequestView requestInAppDeletion(UUID userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (!UserAccountRules.canRequestDeletion(user.getAccountState())) {
            throw new ApiProblemException(409, "DELETION_ALREADY_REQUESTED", "Account deletion is already in progress or completed.");
        }
        Instant now = clock.instant();
        AccountState previousState = user.getAccountState();
        user.setAccountState(AccountState.PENDING_DELETION);
        user.incrementEligibilityVersion();
        user.setUpdatedAt(now);
        userRepository.save(user);

        eventPublisher.publishEvent(new UserAccountStateChangedEvent(userId, previousState, AccountState.PENDING_DELETION, now));

        DeletionRequestEntity request = deletionRepository.save(new DeletionRequestEntity(
                UUID.randomUUID(),
                userId,
                DeletionRequestEntity.STATUS_SCHEDULED,
                DeletionRequestEntity.SOURCE_IN_APP,
                null,
                now,
                now,
                now.plus(RETENTION_WINDOW)
        ));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "user",
                userId,
                "user.deletion_requested",
                "{\"source\":\"IN_APP\"}",
                now));
        return toView(request);
    }

    @Transactional(readOnly = true)
    public UserViews.DeletionRequestView getDeletionRequest(UUID userId, UUID requestId) {
        DeletionRequestEntity request = deletionRepository.findByIdAndUserId(requestId, userId)
                .orElseThrow(() -> new ApiProblemException(404, "DELETION_REQUEST_NOT_FOUND", "Deletion request not found."));
        return toView(request);
    }

    /** Public web deletion request with anti-enumeration; returns empty opaque token if phone unknown. */
    @Transactional
    public Optional<String> requestPublicDeletion(String rawPhone) {
        String normalized = dataProtector.normalizeE164(rawPhone);
        String digest = dataProtector.lookupDigest(normalized);
        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent("deletion:public:cooldown:" + digest, "1", PUBLIC_DELETION_COOLDOWN);
        if (!Boolean.TRUE.equals(acquired)) {
            throw new ApiProblemException(429, "DELETION_THROTTLED",
                    "Please wait before requesting another deletion verification.", PUBLIC_DELETION_COOLDOWN.toSeconds());
        }
        Optional<UserContactEntity> contact = contactRepository.findByPhoneLookupDigest(digest);
        if (contact.isEmpty()) {
            return Optional.empty();
        }
        UserEntity user = userRepository.findById(contact.get().getUserId()).orElse(null);
        if (user == null || !UserAccountRules.canRequestDeletion(user.getAccountState())) {
            return Optional.empty();
        }
        byte[] rawBytes = new byte[24];
        secureRandom.nextBytes(rawBytes);
        String opaqueToken = Base64.getUrlEncoder().withoutPadding().encodeToString(rawBytes);
        String tokenDigest = dataProtector.hashSecret(opaqueToken);
        Instant now = clock.instant();
        deletionRepository.save(new DeletionRequestEntity(
                UUID.randomUUID(),
                user.getId(),
                DeletionRequestEntity.STATUS_PENDING_VERIFICATION,
                DeletionRequestEntity.SOURCE_PUBLIC_WEB,
                tokenDigest,
                now,
                null,
                null
        ));
        return Optional.of(opaqueToken);
    }

    @Transactional
    public UserViews.DeletionRequestView verifyPublicDeletionOwnership(String opaqueToken) {
        String tokenDigest = dataProtector.hashSecret(opaqueToken);
        DeletionRequestEntity request = deletionRepository.findByOpaqueTokenDigest(tokenDigest)
                .orElseThrow(() -> new ApiProblemException(404, "DELETION_REQUEST_NOT_FOUND", "Deletion request not found."));
        if (!DeletionRequestEntity.STATUS_PENDING_VERIFICATION.equals(request.getStatus())) {
            throw new ApiProblemException(409, "DELETION_ALREADY_VERIFIED", "Deletion request was already verified.");
        }
        UserEntity user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        Instant now = clock.instant();
        AccountState previousState = user.getAccountState();
        user.setAccountState(AccountState.PENDING_DELETION);
        user.incrementEligibilityVersion();
        user.setUpdatedAt(now);
        userRepository.save(user);

        eventPublisher.publishEvent(new UserAccountStateChangedEvent(user.getId(), previousState, AccountState.PENDING_DELETION, now));

        request.setStatus(DeletionRequestEntity.STATUS_SCHEDULED);
        request.setVerifiedAt(now);
        request.setScheduledErasureAt(now.plus(RETENTION_WINDOW));
        deletionRepository.save(request);

        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "user",
                user.getId(),
                "user.deletion_requested",
                "{\"source\":\"PUBLIC_WEB\"}",
                now));
        return toView(request);
    }

    private UserViews.DeletionRequestView toView(DeletionRequestEntity entity) {
        return new UserViews.DeletionRequestView(
                entity.getId(),
                entity.getStatus(),
                entity.getSource(),
                entity.getLegalHoldReason(),
                entity.getRequestedAt(),
                entity.getVerifiedAt(),
                entity.getScheduledErasureAt(),
                entity.getCompletedAt()
        );
    }
}
