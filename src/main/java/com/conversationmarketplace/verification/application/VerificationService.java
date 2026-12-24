package com.conversationmarketplace.verification.application;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import com.conversationmarketplace.verification.contracts.*;
import com.conversationmarketplace.verification.domain.VerificationRules;
import com.conversationmarketplace.verification.infrastructure.VerificationRecordEntity;
import com.conversationmarketplace.verification.infrastructure.VerificationRecordJpaRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class VerificationService implements VerificationContract {
    private final VerificationRecordJpaRepository repository;
    private final Map<String, KycProviderPort> providersByName;
    private final KycProviderPort defaultProvider;
    private final UserAccountContract userAccountContract;
    private final ObjectProvider<ApplicationOwnershipPort> ownershipPortProvider;
    private final EventOutbox outbox;
    private final ObjectMapper objectMapper;
    private final Clock clock = Clock.systemUTC();

    public VerificationService(
            VerificationRecordJpaRepository repository,
            List<KycProviderPort> providers,
            UserAccountContract userAccountContract,
            ObjectProvider<ApplicationOwnershipPort> ownershipPortProvider,
            EventOutbox outbox,
            ObjectMapper objectMapper) {
        this.repository = repository;
        this.providersByName = providers.stream()
                .collect(Collectors.toUnmodifiableMap(KycProviderPort::providerName, Function.identity()));
        this.defaultProvider = providers.stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("No KycProviderPort configured"));
        this.userAccountContract = userAccountContract;
        this.ownershipPortProvider = ownershipPortProvider;
        this.outbox = outbox;
        this.objectMapper = objectMapper;
    }

    public record KycWebhookEvent(
            String providerReference,
            VerificationStatus status,
            Boolean ageOver18,
            Instant expiresAt,
            String reasonCode
    ) {
    }

    @Override
    @Transactional
    public VerificationViews.VerificationSessionView initiateVerification(UUID userId, UUID applicationId, String providerOrNull) {
        UserSnapshot user = userAccountContract.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (!user.isMarketplaceEligible()) {
            throw new ApiProblemException(403, "ACCOUNT_UNAVAILABLE", "Account must be active before KYC verification.");
        }
        ApplicationOwnershipPort ownershipPort = ownershipPortProvider.getIfAvailable();
        if (ownershipPort != null) {
            ownershipPort.requireOwnedApplication(userId, applicationId);
        }
        KycProviderPort provider = resolveProvider(providerOrNull);
        Instant now = clock.instant();
        KycProviderPort.HostedVerificationSession hosted = provider.createHostedSession(userId, applicationId);
        VerificationRecordEntity record = repository.save(new VerificationRecordEntity(
                UUID.randomUUID(),
                userId,
                applicationId,
                provider.providerName(),
                hosted.providerReference(),
                hosted.hostedSessionUrl(),
                now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "verification",
                record.getId(),
                "verification.initiated",
                "{\"provider\":\"" + provider.providerName() + "\"}",
                now));
        return toView(record, now);
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationViews.VerificationSessionView getForApplicant(UUID userId, UUID applicationId) {
        ApplicationOwnershipPort ownershipPort = ownershipPortProvider.getIfAvailable();
        if (ownershipPort != null) {
            ownershipPort.requireOwnedApplication(userId, applicationId);
        }
        VerificationRecordEntity record = repository.findTopByApplicationIdOrderByCreatedAtDesc(applicationId)
                .orElseThrow(() -> new ApiProblemException(404, "VERIFICATION_NOT_FOUND", "Verification record not found."));
        if (!record.getUserId().equals(userId)) {
            throw new ApiProblemException(404, "VERIFICATION_NOT_FOUND", "Verification record not found.");
        }
        return toView(record, clock.instant());
    }

    @Override
    @Transactional(readOnly = true)
    public VerificationViews.VerificationSessionView getForReviewer(UUID applicationId) {
        VerificationRecordEntity record = repository.findTopByApplicationIdOrderByCreatedAtDesc(applicationId)
                .orElseThrow(() -> new ApiProblemException(404, "VERIFICATION_NOT_FOUND", "Verification record not found."));
        return toView(record, clock.instant());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isApplicationVerified(UUID applicationId, Instant at) {
        return repository.findTopByApplicationIdOrderByCreatedAtDesc(applicationId)
                .map(r -> VerificationRules.isVerifiedAndValid(r.getStatus(), r.isAgeOver18(), r.getExpiresAt(), at))
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isUserVerified(UUID userId, Instant at) {
        return repository.findTopByUserIdOrderByCreatedAtDesc(userId)
                .map(r -> VerificationRules.isVerifiedAndValid(r.getStatus(), r.isAgeOver18(), r.getExpiresAt(), at))
                .orElse(false);
    }

    @Transactional
    public VerificationViews.VerificationSessionView processWebhook(String providerName, String signature, String rawBody) {
        KycProviderPort provider = providersByName.get(providerName);
        if (provider == null || !provider.verifyWebhookSignature(rawBody, signature)) {
            throw new ApiProblemException(401, "INVALID_WEBHOOK_SIGNATURE", "Webhook signature verification failed.");
        }
        KycWebhookEvent event;
        try {
            event = objectMapper.readValue(rawBody, KycWebhookEvent.class);
        } catch (Exception ex) {
            throw new ApiProblemException(400, "BAD_REQUEST", "Malformed verification webhook payload.");
        }
        if (event.providerReference() == null || event.providerReference().isBlank() || event.status() == null) {
            throw new ApiProblemException(400, "BAD_REQUEST", "Missing required webhook fields.");
        }
        VerificationRecordEntity record = repository.findByProviderAndProviderReference(providerName, event.providerReference())
                .orElseThrow(() -> new ApiProblemException(404, "VERIFICATION_NOT_FOUND", "Verification reference not found."));

        Instant now = clock.instant();
        record.setStatus(event.status());
        if (event.status() == VerificationStatus.VERIFIED) {
            boolean adult = Boolean.TRUE.equals(event.ageOver18());
            record.setAgeOver18(adult);
            record.setVerifiedAt(now);
            record.setExpiresAt(event.expiresAt());
            if (!adult) {
                record.setStatus(VerificationStatus.FAILED);
                record.setReasonCode("AGE_REQUIREMENT_NOT_MET");
            } else {
                record.setReasonCode(null);
            }
        } else {
            record.setAgeOver18(Boolean.TRUE.equals(event.ageOver18()));
            record.setReasonCode(event.reasonCode());
        }
        record.setUpdatedAt(now);
        repository.save(record);

        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "verification",
                record.getId(),
                "verification.status_updated",
                "{\"status\":\"" + record.getStatus().name() + "\"}",
                now));
        return toView(record, now);
    }

    private KycProviderPort resolveProvider(String providerOrNull) {
        if (providerOrNull == null || providerOrNull.isBlank()) {
            return defaultProvider;
        }
        KycProviderPort port = providersByName.get(providerOrNull);
        if (port == null) {
            throw new ApiProblemException(422, "UNKNOWN_KYC_PROVIDER", "Requested KYC provider is not supported.");
        }
        return port;
    }

    private VerificationViews.VerificationSessionView toView(VerificationRecordEntity r, Instant now) {
        return new VerificationViews.VerificationSessionView(
                r.getId(),
                r.getApplicationId(),
                r.getProvider(),
                r.getProviderReference(),
                r.getHostedSessionUrl(),
                VerificationRules.effectiveStatus(r.getStatus(), r.getExpiresAt(), now),
                r.isAgeOver18(),
                r.getVerifiedAt(),
                r.getExpiresAt(),
                r.getReasonCode()
        );
    }
}
