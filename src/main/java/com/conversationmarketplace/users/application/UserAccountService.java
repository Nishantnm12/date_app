package com.conversationmarketplace.users.application;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.platform.contracts.SensitiveDataProtector;
import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.PolicyKind;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserAccountStateChangedEvent;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import com.conversationmarketplace.users.domain.UserAccountRules;
import com.conversationmarketplace.users.infrastructure.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class UserAccountService implements UserAccountContract {
    private final UserJpaRepository userRepository;
    private final UserContactJpaRepository contactRepository;
    private final PolicyVersionJpaRepository policyRepository;
    private final ConsentRecordJpaRepository consentRepository;
    private final SensitiveDataProtector dataProtector;
    private final EventOutbox outbox;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock = Clock.systemUTC();

    public UserAccountService(
            UserJpaRepository userRepository,
            UserContactJpaRepository contactRepository,
            PolicyVersionJpaRepository policyRepository,
            ConsentRecordJpaRepository consentRepository,
            SensitiveDataProtector dataProtector,
            EventOutbox outbox,
            ApplicationEventPublisher eventPublisher) {
        this.userRepository = userRepository;
        this.contactRepository = contactRepository;
        this.policyRepository = policyRepository;
        this.consentRepository = consentRepository;
        this.dataProtector = dataProtector;
        this.outbox = outbox;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public UserSnapshot findOrCreateOnboardingUser(String normalizedE164Phone) {
        String normalized = dataProtector.normalizeE164(normalizedE164Phone);
        String digest = dataProtector.lookupDigest(normalized);
        Optional<UserContactEntity> existing = contactRepository.findByPhoneLookupDigest(digest);
        if (existing.isPresent()) {
            UserEntity user = userRepository.findById(existing.get().getUserId())
                    .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
            return toSnapshot(user);
        }
        Instant now = clock.instant();
        UUID userId = UUID.randomUUID();
        UserEntity user = userRepository.save(new UserEntity(userId, now));
        String ciphertext = dataProtector.encrypt(normalized);
        contactRepository.save(new UserContactEntity(
                UUID.randomUUID(), userId, ciphertext, digest, dataProtector.currentKeyVersion(), now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "user",
                userId,
                "user.onboarding_started",
                "{\"accountState\":\"ONBOARDING\"}",
                now));
        return toSnapshot(user);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSnapshot> findById(UUID userId) {
        return userRepository.findById(userId).map(this::toSnapshot);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSnapshot> findByPhone(String normalizedE164Phone) {
        String normalized = dataProtector.normalizeE164(normalizedE164Phone);
        String digest = dataProtector.lookupDigest(normalized);
        return contactRepository.findByPhoneLookupDigest(digest)
                .flatMap(contact -> userRepository.findById(contact.getUserId()))
                .map(this::toSnapshot);
    }

    @Override
    @Transactional
    public long incrementEligibilityVersion(UUID userId) {
        UserEntity user = requireUser(userId);
        user.incrementEligibilityVersion();
        user.setUpdatedAt(clock.instant());
        userRepository.save(user);
        return user.getEligibilityVersion();
    }

    @Override
    @Transactional
    public void suspendUserAccount(UUID userId, String reason) {
        UserEntity user = requireUser(userId);
        if (user.getAccountState() == AccountState.PENDING_DELETION || user.getAccountState() == AccountState.DELETED) {
            return;
        }
        Instant now = clock.instant();
        AccountState previous = user.getAccountState();
        user.setAccountState(AccountState.SUSPENDED);
        user.incrementEligibilityVersion();
        user.setUpdatedAt(now);
        userRepository.save(user);
        eventPublisher.publishEvent(new UserAccountStateChangedEvent(userId, previous, AccountState.SUSPENDED, now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "user",
                userId,
                "user.suspended",
                "{\"reason\":\"" + (reason == null ? "" : reason.replace("\"", "'")) + "\"}",
                now));
    }

    @Override
    @Transactional
    public void reactivateUserAccount(UUID userId, String reason) {
        UserEntity user = requireUser(userId);
        if (user.getAccountState() != AccountState.SUSPENDED) {
            return;
        }
        if (!user.getAdultStatus().isAdultEligible()) {
            throw new ApiProblemException(422, "ADULT_ELIGIBILITY_REQUIRED", "Adult eligibility is required to reactivate.");
        }
        Instant now = clock.instant();
        AccountState previous = user.getAccountState();
        user.setAccountState(AccountState.ACTIVE);
        user.incrementEligibilityVersion();
        user.setUpdatedAt(now);
        userRepository.save(user);
        eventPublisher.publishEvent(new UserAccountStateChangedEvent(userId, previous, AccountState.ACTIVE, now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "user",
                userId,
                "user.reactivated",
                "{\"reason\":\"" + (reason == null ? "" : reason.replace("\"", "'")) + "\"}",
                now));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserSnapshot> searchUsers(String normalizedE164PhoneOrNull, AccountState stateOrNull, int page, int size) {
        int boundedSize = Math.min(Math.max(size, 1), 100);
        int boundedPage = Math.max(page, 0);
        if (normalizedE164PhoneOrNull != null && !normalizedE164PhoneOrNull.isBlank()) {
            return findByPhone(normalizedE164PhoneOrNull)
                    .filter(u -> stateOrNull == null || u.accountState() == stateOrNull)
                    .map(List::of)
                    .orElse(List.of());
        }
        var pageable = PageRequest.of(boundedPage, boundedSize);
        var result = stateOrNull != null
                ? userRepository.findByAccountState(stateOrNull, pageable)
                : userRepository.findAll(pageable);
        return result.stream().map(this::toSnapshot).toList();
    }

    @Transactional(readOnly = true)
    public UserViews.ProfileView getMe(UUID userId) {
        return toProfileView(toSnapshot(requireUser(userId)));
    }

    @Transactional
    public UserViews.ProfileView updateProfile(UUID userId, String displayName, String locale) {
        UserEntity user = requireUser(userId);
        if (!UserAccountRules.canUpdateProfile(user.getAccountState())) {
            throw new ApiProblemException(409, "ACCOUNT_STATE_INVALID", "Account cannot update profile in its current state.");
        }
        if (displayName != null) {
            user.setDisplayName(displayName.trim());
        }
        if (locale != null && !locale.isBlank()) {
            user.setLocale(locale.trim());
        }
        user.setUpdatedAt(clock.instant());
        userRepository.save(user);
        return toProfileView(toSnapshot(user));
    }

    @Transactional(readOnly = true)
    public List<UserViews.PolicyView> listActivePolicies() {
        return policyRepository.findByActiveTrueOrderByKindAscVersionAsc().stream()
                .map(this::toPolicyView)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserViews.PolicyView getPolicy(PolicyKind kind, String version) {
        PolicyVersionEntity policy = policyRepository.findByKindAndVersion(kind, version)
                .orElseThrow(() -> new ApiProblemException(404, "POLICY_NOT_FOUND", "Policy version not found."));
        return toPolicyView(policy);
    }

    @Transactional(readOnly = true)
    public List<UserViews.ConsentView> getConsents(UUID userId) {
        requireUser(userId);
        var policiesById = policyRepository.findAll().stream()
                .collect(java.util.stream.Collectors.toMap(PolicyVersionEntity::getId, p -> p));
        return consentRepository.findByUserIdAndRevokedAtIsNull(userId).stream()
                .map(c -> {
                    PolicyVersionEntity p = policiesById.get(c.getPolicyVersionId());
                    return new UserViews.ConsentView(c.getId(), p.getKind(), p.getVersion(), c.getAcceptedAt());
                })
                .toList();
    }

    @Transactional
    public UserViews.ConsentView acceptConsent(UUID userId, PolicyKind kind, String version) {
        UserEntity user = requireUser(userId);
        if (user.getAccountState() == AccountState.DELETED || user.getAccountState() == AccountState.PENDING_DELETION) {
            throw new ApiProblemException(409, "ACCOUNT_STATE_INVALID", "Account cannot accept consents in its current state.");
        }
        PolicyVersionEntity policy = policyRepository.findByKindAndVersion(kind, version)
                .filter(PolicyVersionEntity::isActive)
                .orElseThrow(() -> new ApiProblemException(404, "POLICY_NOT_FOUND", "Active policy version not found."));
        if (consentRepository.existsByUserIdAndPolicyVersionIdAndRevokedAtIsNull(userId, policy.getId())) {
            var existing = consentRepository.findByUserIdAndRevokedAtIsNull(userId).stream()
                    .filter(c -> c.getPolicyVersionId().equals(policy.getId()))
                    .findFirst()
                    .orElseThrow();
            return new UserViews.ConsentView(existing.getId(), policy.getKind(), policy.getVersion(), existing.getAcceptedAt());
        }
        Instant now = clock.instant();
        ConsentRecordEntity saved = consentRepository.save(new ConsentRecordEntity(UUID.randomUUID(), userId, policy.getId(), now));
        return new UserViews.ConsentView(saved.getId(), policy.getKind(), policy.getVersion(), saved.getAcceptedAt());
    }

    public boolean hasAcceptedAllActivePolicies(UUID userId) {
        List<PolicyVersionEntity> activePolicies = policyRepository.findByActiveTrueOrderByKindAscVersionAsc();
        if (activePolicies.isEmpty()) {
            return false;
        }
        for (PolicyVersionEntity policy : activePolicies) {
            if (!consentRepository.existsByUserIdAndPolicyVersionIdAndRevokedAtIsNull(userId, policy.getId())) {
                return false;
            }
        }
        return true;
    }

    private UserEntity requireUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
    }

    private UserSnapshot toSnapshot(UserEntity user) {
        return new UserSnapshot(
                user.getId(),
                user.getAccountState(),
                user.getAdultStatus(),
                user.getEligibilityVersion(),
                user.getDisplayName(),
                user.getLocale(),
                hasAcceptedAllActivePolicies(user.getId()),
                user.getCreatedAt()
        );
    }

    private UserViews.ProfileView toProfileView(UserSnapshot s) {
        return new UserViews.ProfileView(
                s.id(), s.accountState(), s.adultStatus(), s.eligibilityVersion(),
                s.displayName(), s.locale(), s.requiredPoliciesAccepted(), s.createdAt());
    }

    private UserViews.PolicyView toPolicyView(PolicyVersionEntity p) {
        return new UserViews.PolicyView(
                p.getId(), p.getKind(), p.getVersion(), p.getTitle(),
                p.getContentDigest(), p.getEffectiveAt(), p.isActive());
    }
}
