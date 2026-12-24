package com.conversationmarketplace.users.application;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.users.contracts.AccountState;
import com.conversationmarketplace.users.contracts.AdultStatus;
import com.conversationmarketplace.users.contracts.PolicyKind;
import com.conversationmarketplace.users.domain.UserAccountRules;
import com.conversationmarketplace.users.infrastructure.UserEntity;
import com.conversationmarketplace.users.infrastructure.UserJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class UserOnboardingService {
    private final UserJpaRepository userRepository;
    private final UserAccountService userAccountService;
    private final EventOutbox outbox;
    private final Clock clock = Clock.systemUTC();

    public UserOnboardingService(
            UserJpaRepository userRepository,
            UserAccountService userAccountService,
            EventOutbox outbox) {
        this.userRepository = userRepository;
        this.userAccountService = userAccountService;
        this.outbox = outbox;
    }

    public record PolicyAcceptanceItem(PolicyKind kind, String version) {
    }

    @Transactional(noRollbackFor = ApiProblemException.class)
    public UserViews.ProfileView attestAdult(UUID userId, boolean confirmedAdult) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (!UserAccountRules.canAttestAdult(user.getAccountState(), user.getAdultStatus())) {
            throw new ApiProblemException(409, "ONBOARDING_STATE_INVALID", "Adult attestation is not permitted in current state.");
        }
        Instant now = clock.instant();
        if (!confirmedAdult) {
            user.setAdultStatus(AdultStatus.REJECTED);
            user.setUpdatedAt(now);
            userRepository.save(user);
            throw new ApiProblemException(422, "ADULT_ELIGIBILITY_REQUIRED", "Only adults 18 or older may use this service.");
        }
        user.setAdultStatus(AdultStatus.ATTESTED);
        user.setAdultVerifiedAt(now);
        user.setUpdatedAt(now);
        userRepository.save(user);
        return userAccountService.getMe(userId);
    }

    @Transactional
    public List<UserViews.ConsentView> acceptConsents(UUID userId, List<PolicyAcceptanceItem> items) {
        return items.stream()
                .map(item -> userAccountService.acceptConsent(userId, item.kind(), item.version()))
                .toList();
    }

    @Transactional
    public UserViews.ProfileView completeOnboarding(UUID userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (user.getAccountState() == AccountState.ACTIVE) {
            return userAccountService.getMe(userId);
        }
        boolean policiesAccepted = userAccountService.hasAcceptedAllActivePolicies(userId);
        if (!UserAccountRules.canCompleteOnboarding(user.getAccountState(), user.getAdultStatus(), policiesAccepted)) {
            throw new ApiProblemException(422, "ONBOARDING_INCOMPLETE", "Adult confirmation and all active policy consents are required.");
        }
        Instant now = clock.instant();
        user.setAccountState(AccountState.ACTIVE);
        user.incrementEligibilityVersion();
        user.setUpdatedAt(now);
        userRepository.save(user);
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "user",
                userId,
                "user.activated",
                "{\"accountState\":\"ACTIVE\"}",
                now));
        return userAccountService.getMe(userId);
    }
}
