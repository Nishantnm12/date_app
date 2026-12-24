package com.conversationmarketplace.payouts.application;

import com.conversationmarketplace.earnings.contracts.EarningsContract;
import com.conversationmarketplace.ledger.contracts.AccountType;
import com.conversationmarketplace.ledger.contracts.EntrySide;
import com.conversationmarketplace.ledger.contracts.LedgerContract;
import com.conversationmarketplace.payments.contracts.PaymentComplianceGate;
import com.conversationmarketplace.payouts.contracts.PayoutProviderPort;
import com.conversationmarketplace.payouts.contracts.PayoutState;
import com.conversationmarketplace.payouts.contracts.PayoutsContract;
import com.conversationmarketplace.payouts.domain.PayoutRules;
import com.conversationmarketplace.payouts.infrastructure.*;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.platform.contracts.SensitiveDataProtector;
import com.conversationmarketplace.safety.contracts.SafetyContract;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PayoutService implements PayoutsContract {
    private final PayoutListenerLockJpaRepository lockRepository;
    private final PayoutBeneficiaryJpaRepository beneficiaryRepository;
    private final PayoutTermsVersionJpaRepository termsVersionRepository;
    private final PayoutTermsAcknowledgementJpaRepository termsAckRepository;
    private final PayoutHoldJpaRepository holdRepository;
    private final PayoutRequestJpaRepository payoutRepository;
    private final PayoutAllocationJpaRepository payoutAllocationRepository;
    private final PayoutAttemptJpaRepository attemptRepository;
    private final PayoutWebhookInboxJpaRepository webhookInboxRepository;
    private final Map<String, PayoutProviderPort> providersByName;
    private final PaymentComplianceGate complianceGate;
    private final EarningsContract earningsContract;
    private final LedgerContract ledgerContract;
    private final SafetyContract safetyContract;
    private final SensitiveDataProtector dataProtector;
    private final EventOutbox outbox;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate txTemplate;
    private final Clock clock = Clock.systemUTC();

    public PayoutService(
            PayoutListenerLockJpaRepository lockRepository,
            PayoutBeneficiaryJpaRepository beneficiaryRepository,
            PayoutTermsVersionJpaRepository termsVersionRepository,
            PayoutTermsAcknowledgementJpaRepository termsAckRepository,
            PayoutHoldJpaRepository holdRepository,
            PayoutRequestJpaRepository payoutRepository,
            PayoutAllocationJpaRepository payoutAllocationRepository,
            PayoutAttemptJpaRepository attemptRepository,
            PayoutWebhookInboxJpaRepository webhookInboxRepository,
            List<PayoutProviderPort> providers,
            PaymentComplianceGate complianceGate,
            EarningsContract earningsContract,
            LedgerContract ledgerContract,
            SafetyContract safetyContract,
            SensitiveDataProtector dataProtector,
            EventOutbox outbox,
            ObjectMapper objectMapper,
            PlatformTransactionManager txManager) {
        this.lockRepository = lockRepository;
        this.beneficiaryRepository = beneficiaryRepository;
        this.termsVersionRepository = termsVersionRepository;
        this.termsAckRepository = termsAckRepository;
        this.holdRepository = holdRepository;
        this.payoutRepository = payoutRepository;
        this.payoutAllocationRepository = payoutAllocationRepository;
        this.attemptRepository = attemptRepository;
        this.webhookInboxRepository = webhookInboxRepository;
        this.providersByName = providers.stream()
                .collect(Collectors.toUnmodifiableMap(PayoutProviderPort::providerName, Function.identity()));
        this.complianceGate = complianceGate;
        this.earningsContract = earningsContract;
        this.ledgerContract = ledgerContract;
        this.safetyContract = safetyContract;
        this.dataProtector = dataProtector;
        this.outbox = outbox;
        this.objectMapper = objectMapper;
        this.txTemplate = new TransactionTemplate(txManager);
    }

    public record PayoutWebhookPayload(
            String eventId,
            UUID payoutId,
            String transferRef,
            String eventType,
            long amountPaise,
            String currency,
            String failureReason
    ) {
    }

    public PayoutViews.BeneficiaryView verifyBeneficiary(
            UUID listenerId,
            String providerName,
            String accountTypeHint,
            String destinationInput,
            String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ApiProblemException(400, "IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key header is required.");
        }
        Instant now = clock.instant();
        complianceGate.requireScopeApproved(PaymentComplianceGate.SCOPE_PAYOUT_DISBURSEMENT, now);
        PayoutProviderPort provider = resolveProvider(providerName);

        UUID beneficiaryId = UUID.randomUUID();
        PayoutProviderPort.BeneficiaryVerificationResult res = provider.verifyBeneficiary(
                listenerId, beneficiaryId, accountTypeHint, destinationInput, idempotencyKey.trim());

        Instant updatedAt = clock.instant();
        return txTemplate.execute(status -> {
            String idStatus = res.identityVerified() ? PayoutBeneficiaryEntity.STATUS_VERIFIED : PayoutBeneficiaryEntity.STATUS_FAILED;
            String bankStatus = res.bankUpiVerified() ? PayoutBeneficiaryEntity.STATUS_VERIFIED : PayoutBeneficiaryEntity.STATUS_FAILED;
            String taxStatus = res.taxCheckVerified() ? PayoutBeneficiaryEntity.STATUS_VERIFIED : PayoutBeneficiaryEntity.STATUS_FAILED;
            Instant verifiedAt = (res.identityVerified() && res.bankUpiVerified() && res.taxCheckVerified()) ? updatedAt : null;
            PayoutBeneficiaryEntity saved = beneficiaryRepository.save(new PayoutBeneficiaryEntity(
                    beneficiaryId,
                    listenerId,
                    provider.providerName(),
                    res.destinationToken(),
                    res.maskedDestination(),
                    idStatus,
                    bankStatus,
                    taxStatus,
                    verifiedAt,
                    updatedAt));
            return toBeneficiaryView(saved);
        });
    }

    @Transactional(readOnly = true)
    public PayoutViews.BeneficiaryView getMyBeneficiary(UUID listenerId, UUID beneficiaryId) {
        PayoutBeneficiaryEntity b = beneficiaryRepository.findByIdAndListenerId(beneficiaryId, listenerId)
                .orElseThrow(() -> new ApiProblemException(404, "BENEFICIARY_NOT_FOUND", "Payout beneficiary not found."));
        return toBeneficiaryView(b);
    }

    @Transactional
    public PayoutViews.PayoutTermsView publishTermsVersion(
            UUID adminId,
            String version,
            long thresholdPaise,
            String frequency,
            String deductionPolicyRef,
            String cutoffPolicyRef,
            Instant effectiveAt) {
        Instant now = clock.instant();
        PayoutTermsVersionEntity saved = termsVersionRepository.save(new PayoutTermsVersionEntity(
                UUID.randomUUID(),
                version.trim(),
                thresholdPaise,
                frequency.trim(),
                deductionPolicyRef.trim(),
                cutoffPolicyRef.trim(),
                effectiveAt == null ? now : effectiveAt,
                adminId,
                now));
        return toTermsView(saved, false);
    }

    @Transactional(readOnly = true)
    public PayoutViews.PayoutTermsView getCurrentTerms(UUID listenerId) {
        Instant now = clock.instant();
        PayoutTermsVersionEntity terms = termsVersionRepository
                .findFirstByEffectiveAtLessThanEqualOrderByEffectiveAtDescCreatedAtDesc(now)
                .orElseThrow(() -> new ApiProblemException(404, "PAYOUT_TERMS_NOT_FOUND", "No active payout terms published."));
        boolean acked = termsAckRepository.findByListenerIdAndVersionId(listenerId, terms.getId()).isPresent();
        return toTermsView(terms, acked);
    }

    @Transactional
    public PayoutViews.PayoutTermsView acceptCurrentTerms(UUID listenerId, UUID versionId) {
        PayoutTermsVersionEntity terms = termsVersionRepository.findById(versionId)
                .orElseThrow(() -> new ApiProblemException(404, "PAYOUT_TERMS_NOT_FOUND", "Payout terms version not found."));
        if (termsAckRepository.findByListenerIdAndVersionId(listenerId, versionId).isEmpty()) {
            termsAckRepository.save(new PayoutTermsAcknowledgementEntity(
                    UUID.randomUUID(), listenerId, versionId, clock.instant()));
        }
        return toTermsView(terms, true);
    }

    @Transactional
    public PayoutViews.PayoutRequestView requestPayout(
            UUID listenerId,
            UUID beneficiaryId,
            long amountPaise,
            String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ApiProblemException(400, "IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key header is required.");
        }
        String trimmedKey = idempotencyKey.trim();
        String digest = dataProtector.hashSecret(listenerId + "|" + beneficiaryId + "|" + amountPaise + "|INR");

        Optional<PayoutRequestEntity> existingOpt = payoutRepository.findByListenerIdAndIdempotencyKey(listenerId, trimmedKey);
        if (existingOpt.isPresent()) {
            PayoutRequestEntity existing = existingOpt.get();
            if (!existing.getRequestDigest().equals(digest)) {
                throw new ApiProblemException(409, "IDEMPOTENCY_CONFLICT", "Payout idempotency key reused with different payload.");
            }
            return toPayoutView(existing);
        }

        Instant now = clock.instant();
        complianceGate.requireScopeApproved(PaymentComplianceGate.SCOPE_PAYOUT_DISBURSEMENT, now);
        acquireListenerLock(listenerId, now);

        requireNoActiveHoldOrSafetyRestriction(listenerId, now);

        PayoutBeneficiaryEntity beneficiary = beneficiaryRepository.findByIdAndListenerId(beneficiaryId, listenerId)
                .orElseThrow(() -> new ApiProblemException(404, "BENEFICIARY_NOT_FOUND", "Payout beneficiary not found."));
        if (!beneficiary.isFullyVerified()) {
            throw new ApiProblemException(409, "BENEFICIARY_NOT_VERIFIED",
                    "Verified identity, bank/UPI destination, and tax check are required before payout.");
        }

        Optional<PayoutTermsVersionEntity> activeTerms = termsVersionRepository
                .findFirstByEffectiveAtLessThanEqualOrderByEffectiveAtDescCreatedAtDesc(now);
        long thresholdPaise = 1L;
        if (activeTerms.isPresent()) {
            PayoutTermsVersionEntity terms = activeTerms.get();
            if (termsAckRepository.findByListenerIdAndVersionId(listenerId, terms.getId()).isEmpty()) {
                throw new ApiProblemException(409, "PAYOUT_TERMS_ACCEPTANCE_REQUIRED",
                        "Current payout terms must be accepted before requesting payout.");
            }
            thresholdPaise = terms.getThresholdPaise();
        }
        try {
            PayoutRules.validateRequestAmount(amountPaise, thresholdPaise);
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Payout amount is invalid or below minimum threshold.");
        }

        UUID payoutId = UUID.randomUUID();
        List<EarningsContract.EarningAllocationSlice> slices = earningsContract.reserveAvailableForPayout(
                listenerId, amountPaise, "payout:" + payoutId);

        UUID listenerPayable = ledgerContract.getOrCreateUserAccount(
                listenerId, LedgerContract.CODE_LISTENER_PAYABLE, AccountType.LIABILITY, EntrySide.CREDIT);
        UUID inTransit = ledgerContract.getSystemAccount(LedgerContract.CODE_PAYOUT_IN_TRANSIT);
        LedgerContract.PostedJournalView reserveJournal = ledgerContract.postBalancedJournal(new LedgerContract.PostingRequest(
                "PAYOUT_RESERVE",
                payoutId,
                "payout-reserve:" + payoutId,
                LedgerContract.CURRENCY_INR,
                "Reserve listener payout " + payoutId,
                List.of(
                        new LedgerContract.PostingLine(listenerPayable, EntrySide.DEBIT, amountPaise),
                        new LedgerContract.PostingLine(inTransit, EntrySide.CREDIT, amountPaise))));

        PayoutRequestEntity saved = payoutRepository.save(new PayoutRequestEntity(
                payoutId,
                listenerId,
                beneficiaryId,
                amountPaise,
                LedgerContract.CURRENCY_INR,
                beneficiary.getProvider(),
                trimmedKey,
                digest,
                reserveJournal.journalId(),
                now));

        for (EarningsContract.EarningAllocationSlice slice : slices) {
            payoutAllocationRepository.save(new PayoutAllocationEntity(
                    UUID.randomUUID(), payoutId, slice.earningId(), slice.amountPaise(), now));
        }

        outbox.append(new OutboxEvent(
                UUID.randomUUID(), "payout", payoutId,
                "payouts.requested", "{\"listenerId\":\"" + listenerId + "\",\"amountPaise\":" + amountPaise + "}", now));
        return toPayoutView(saved);
    }

    public PayoutViews.PayoutRequestView decidePayout(UUID reviewerId, UUID payoutId, boolean approve, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Payout decision reason is required.");
        }
        String trimmedReason = reason.trim();

        DispatchPlan plan = txTemplate.execute(status -> prepareDecisionInternal(reviewerId, payoutId, approve, trimmedReason));
        if (plan == null) {
            throw new IllegalStateException("Payout decision transaction returned null");
        }
        if (!plan.shouldDispatch()) {
            return plan.view();
        }

        PayoutProviderPort provider = resolveProvider(plan.provider());
        PayoutProviderPort.PayoutTransferResult result;
        try {
            result = provider.initiateTransfer(
                    payoutId,
                    plan.destinationToken(),
                    plan.amountPaise(),
                    LedgerContract.CURRENCY_INR,
                    plan.attemptIdempotencyKey());
        } catch (ApiProblemException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            result = new PayoutProviderPort.PayoutTransferResult(
                    PayoutProviderPort.PayoutTransferStatus.UNKNOWN, null, ex.getClass().getSimpleName());
        }

        PayoutProviderPort.PayoutTransferResult finalResult = result;
        return txTemplate.execute(status -> applyTransferOutcomeInternal(
                payoutId,
                plan.attemptId(),
                finalResult.status(),
                finalResult.transferRef(),
                finalResult.failureReason(),
                "dispatch"));
    }

    @Override
    @Transactional
    public UUID placeSafetyHold(UUID actorId, UUID listenerId, UUID caseId, String ruleVersion, String reason, Instant endsAtOrNull) {
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Payout hold reason is required.");
        }
        Instant now = clock.instant();
        acquireListenerLock(listenerId, now);
        PayoutHoldEntity hold = holdRepository.save(new PayoutHoldEntity(
                UUID.randomUUID(),
                listenerId,
                caseId,
                reason.trim(),
                (ruleVersion == null || ruleVersion.isBlank()) ? "1.0" : ruleVersion.trim(),
                actorId,
                now,
                endsAtOrNull,
                now));
        return hold.getId();
    }

    @Transactional
    public PayoutViews.PayoutHoldView createHold(
            UUID actorId, UUID listenerId, UUID caseId, String ruleVersion, String reason, Instant endsAtOrNull) {
        UUID holdId = placeSafetyHold(actorId, listenerId, caseId, ruleVersion, reason, endsAtOrNull);
        return toHoldView(holdRepository.findById(holdId).orElseThrow());
    }

    @Transactional
    public PayoutViews.PayoutHoldView releaseHold(UUID actorId, UUID holdId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Hold release reason is required.");
        }
        PayoutHoldEntity hold = holdRepository.findByIdForUpdate(holdId)
                .orElseThrow(() -> new ApiProblemException(404, "PAYOUT_HOLD_NOT_FOUND", "Payout hold not found."));
        Instant now = clock.instant();
        acquireListenerLock(hold.getListenerId(), now);
        if (!hold.isActive()) {
            return toHoldView(hold);
        }
        hold.setActive(false);
        hold.setReleasedBy(actorId);
        hold.setReleaseReason(reason.trim());
        hold.setUpdatedAt(now);
        holdRepository.save(hold);
        return toHoldView(hold);
    }

    @Transactional
    public PayoutViews.PayoutWebhookAckView processWebhook(String providerName, String signature, String rawBody) {
        PayoutProviderPort provider = providersByName.get(providerName);
        if (provider == null || !provider.verifyWebhookSignature(rawBody, signature)) {
            throw new ApiProblemException(401, "INVALID_WEBHOOK_SIGNATURE", "Payout webhook signature verification failed.");
        }
        Instant now = clock.instant();
        complianceGate.requireScopeApproved(PaymentComplianceGate.SCOPE_PAYOUT_DISBURSEMENT, now);

        PayoutWebhookPayload payload;
        try {
            payload = objectMapper.readValue(rawBody, PayoutWebhookPayload.class);
        } catch (Exception ex) {
            throw new ApiProblemException(400, "BAD_REQUEST", "Malformed payout webhook payload.");
        }
        if (payload.eventId() == null || payload.eventId().isBlank() || payload.eventType() == null || payload.eventType().isBlank()) {
            throw new ApiProblemException(400, "BAD_REQUEST", "Missing required payout webhook fields.");
        }

        String payloadDigest = dataProtector.hashSecret(rawBody);
        Optional<PayoutWebhookInboxEntity> existingInbox = webhookInboxRepository.findByProviderAndEventId(providerName, payload.eventId());
        if (existingInbox.isPresent()) {
            if (!existingInbox.get().getPayloadDigest().equals(payloadDigest)) {
                throw new ApiProblemException(409, "WEBHOOK_PAYLOAD_CONFLICT", "Duplicate webhook event ID with mismatched payload.");
            }
            return new PayoutViews.PayoutWebhookAckView(providerName, payload.eventId(), "DUPLICATE_IGNORED");
        }

        PayoutWebhookInboxEntity inbox = webhookInboxRepository.save(new PayoutWebhookInboxEntity(
                UUID.randomUUID(), providerName, payload.eventId(), payloadDigest,
                PayoutWebhookInboxEntity.STATUS_RECEIVED, now));

        PayoutAttemptEntity attempt = (payload.transferRef() != null && !payload.transferRef().isBlank())
                ? attemptRepository.findByProviderAndTransferRef(providerName, payload.transferRef()).orElse(null)
                : null;
        if (attempt == null && payload.payoutId() != null) {
            attempt = attemptRepository.findFirstByPayoutIdOrderByAttemptNoDesc(payload.payoutId()).orElse(null);
        }
        if (attempt == null) {
            inbox.setStatus(PayoutWebhookInboxEntity.STATUS_REJECTED);
            webhookInboxRepository.save(inbox);
            throw new ApiProblemException(404, "PAYOUT_ATTEMPT_NOT_FOUND", "Matching payout attempt not found.");
        }

        PayoutRequestEntity payout = payoutRepository.findByIdForUpdate(attempt.getPayoutId())
                .orElseThrow(() -> new ApiProblemException(404, "PAYOUT_NOT_FOUND", "Payout request not found."));
        if (payload.amountPaise() != payout.getAmountPaise() || !payout.getCurrency().equals(payload.currency())) {
            inbox.setStatus(PayoutWebhookInboxEntity.STATUS_REJECTED);
            webhookInboxRepository.save(inbox);
            throw new ApiProblemException(422, "WEBHOOK_AMOUNT_MISMATCH", "Payout webhook amount or currency mismatch.");
        }

        PayoutProviderPort.PayoutTransferStatus outcome = switch (payload.eventType().toUpperCase(Locale.ROOT)) {
            case "SUCCEEDED", "PAYOUT_SUCCEEDED" -> PayoutProviderPort.PayoutTransferStatus.SUCCEEDED;
            case "FAILED", "PAYOUT_FAILED" -> PayoutProviderPort.PayoutTransferStatus.FAILED;
            default -> PayoutProviderPort.PayoutTransferStatus.UNKNOWN;
        };

        applyTransferOutcomeInternal(
                payout.getId(), attempt.getId(), outcome, payload.transferRef(), payload.failureReason(), "webhook:" + payload.eventId());

        inbox.setStatus(PayoutWebhookInboxEntity.STATUS_PROCESSED);
        webhookInboxRepository.save(inbox);
        return new PayoutViews.PayoutWebhookAckView(providerName, payload.eventId(), "PROCESSED");
    }

    @Transactional(readOnly = true)
    public List<PayoutViews.PayoutRequestView> listMyPayouts(UUID listenerId, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return payoutRepository.findByListenerIdOrderByCreatedAtDescIdDesc(listenerId, pageable).stream()
                .map(PayoutService::toPayoutView)
                .toList();
    }

    @Transactional(readOnly = true)
    public PayoutViews.PayoutRequestView getMyPayout(UUID listenerId, UUID payoutId) {
        PayoutRequestEntity p = payoutRepository.findByIdAndListenerId(payoutId, listenerId)
                .orElseThrow(() -> new ApiProblemException(404, "PAYOUT_NOT_FOUND", "Payout request not found."));
        return toPayoutView(p);
    }

    @Transactional(readOnly = true)
    public List<PayoutViews.PayoutRequestView> listAdminPayouts(int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return payoutRepository.findAllByOrderByCreatedAtDescIdDesc(pageable).stream()
                .map(PayoutService::toPayoutView)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReconciliationPayoutView> listProviderPayouts(String provider, Instant from, Instant to) {
        return payoutRepository.findByProviderAndCreatedAtBetweenOrderByCreatedAtAsc(provider, from, to).stream()
                .map(p -> new ReconciliationPayoutView(
                        p.getId(), p.getListenerId(), p.getProvider(), p.getLatestTransferRef(),
                        p.getAmountPaise(), p.getCurrency(), p.getState(), p.getCreatedAt()))
                .toList();
    }

    private DispatchPlan prepareDecisionInternal(UUID reviewerId, UUID payoutId, boolean approve, String reason) {
        Instant now = clock.instant();
        PayoutRequestEntity payout = payoutRepository.findByIdForUpdate(payoutId)
                .orElseThrow(() -> new ApiProblemException(404, "PAYOUT_NOT_FOUND", "Payout request not found."));

        acquireListenerLock(payout.getListenerId(), now);

        if (!PayoutRules.canAcceptAdminDecision(payout.getState())) {
            throw new ApiProblemException(409, "INVALID_PAYOUT_STATE",
                    "Payout request cannot accept a new decision in state " + payout.getState());
        }

        if (!approve) {
            releasePayoutToAvailableInternal(payout, "payout-reject:" + payoutId, now);
            LedgerContract.PostedJournalView rev = ledgerContract.reverseJournal(
                    payout.getReserveJournalId(),
                    "payout-cancel-rev:" + payoutId,
                    "Cancelled payout " + payoutId + ": " + reason);
            payout.setReversalJournalId(rev.journalId());
            payout.setState(PayoutState.CANCELLED);
            payout.setReviewerId(reviewerId);
            payout.setDecisionReason(reason);
            payout.setUpdatedAt(now);
            payoutRepository.save(payout);
            return new DispatchPlan(toPayoutView(payout), false, null, null, null, 0L, null);
        }

        complianceGate.requireScopeApproved(PaymentComplianceGate.SCOPE_PAYOUT_DISBURSEMENT, now);
        requireNoActiveHoldOrSafetyRestriction(payout.getListenerId(), now);

        PayoutBeneficiaryEntity beneficiary = beneficiaryRepository.findById(payout.getBeneficiaryId())
                .orElseThrow(() -> new IllegalStateException("Missing beneficiary " + payout.getBeneficiaryId()));

        int attemptNo = attemptRepository.countByPayoutId(payoutId) + 1;
        String attemptKey = "payout:" + payoutId + ":attempt:" + attemptNo;
        PayoutAttemptEntity attempt = attemptRepository.save(new PayoutAttemptEntity(
                UUID.randomUUID(), payoutId, attemptNo, beneficiary.getProvider(), attemptKey, now));

        payout.setState(PayoutState.DISPATCHING);
        payout.setReviewerId(reviewerId);
        payout.setDecisionReason(reason);
        payout.setUpdatedAt(now);
        payoutRepository.save(payout);

        return new DispatchPlan(
                toPayoutView(payout),
                true,
                attempt.getId(),
                beneficiary.getProvider(),
                beneficiary.getDestinationToken(),
                payout.getAmountPaise(),
                attemptKey);
    }

    private PayoutViews.PayoutRequestView applyTransferOutcomeInternal(
            UUID payoutId,
            UUID attemptId,
            PayoutProviderPort.PayoutTransferStatus outcome,
            String transferRef,
            String failureReason,
            String sourceRef) {
        Instant now = clock.instant();
        PayoutRequestEntity payout = payoutRepository.findByIdForUpdate(payoutId)
                .orElseThrow(() -> new ApiProblemException(404, "PAYOUT_NOT_FOUND", "Payout request not found."));
        PayoutAttemptEntity attempt = attemptRepository.findByIdForUpdate(attemptId)
                .orElseThrow(() -> new ApiProblemException(404, "PAYOUT_ATTEMPT_NOT_FOUND", "Payout attempt not found."));

        // Confirmed success cannot be undone by late failure callbacks or double-restored.
        if (payout.getState() == PayoutState.PAID) {
            return toPayoutView(payout);
        }
        if (PayoutRules.isTerminalState(payout.getState()) && outcome != PayoutProviderPort.PayoutTransferStatus.SUCCEEDED) {
            return toPayoutView(payout);
        }

        if (transferRef != null && !transferRef.isBlank()) {
            if (attempt.getTransferRef() == null) {
                attempt.setTransferRef(transferRef);
            }
            if (payout.getLatestTransferRef() == null) {
                payout.setLatestTransferRef(transferRef);
            }
        }

        if (outcome == PayoutProviderPort.PayoutTransferStatus.SUCCEEDED) {
            UUID inTransit = ledgerContract.getSystemAccount(LedgerContract.CODE_PAYOUT_IN_TRANSIT);
            UUID clearing = ledgerContract.getSystemAccount(LedgerContract.CODE_PROVIDER_CLEARING);
            LedgerContract.PostedJournalView settleJournal = ledgerContract.postBalancedJournal(new LedgerContract.PostingRequest(
                    "PAYOUT_DISBURSEMENT",
                    payoutId,
                    "payout-settle:" + payoutId,
                    payout.getCurrency(),
                    "Confirmed payout disbursement " + payoutId,
                    List.of(
                            new LedgerContract.PostingLine(inTransit, EntrySide.DEBIT, payout.getAmountPaise()),
                            new LedgerContract.PostingLine(clearing, EntrySide.CREDIT, payout.getAmountPaise()))));

            List<PayoutAllocationEntity> allocations = payoutAllocationRepository.findByPayoutIdOrderByEarningIdAsc(payoutId);
            List<EarningsContract.EarningAllocationSlice> slices = allocations.stream()
                    .peek(a -> {
                        a.setState(PayoutAllocationEntity.STATE_PAID);
                        a.setUpdatedAt(now);
                        payoutAllocationRepository.save(a);
                    })
                    .map(a -> new EarningsContract.EarningAllocationSlice(a.getEarningId(), a.getAmountPaise()))
                    .toList();
            earningsContract.markPayoutPaid(slices, "payout-paid:" + payoutId);

            attempt.setStatus(PayoutAttemptEntity.STATUS_SUCCEEDED);
            payout.setSettlementJournalId(settleJournal.journalId());
            payout.setState(PayoutState.PAID);
        } else if (outcome == PayoutProviderPort.PayoutTransferStatus.FAILED) {
            attempt.setStatus(PayoutAttemptEntity.STATUS_FAILED);
            attempt.setFailureReason(failureReason);
            releasePayoutToAvailableInternal(payout, "payout-failed:" + payoutId, now);
            LedgerContract.PostedJournalView rev = ledgerContract.reverseJournal(
                    payout.getReserveJournalId(),
                    "payout-fail-rev:" + payoutId,
                    "Failed payout disbursement " + payoutId);
            payout.setReversalJournalId(rev.journalId());
            payout.setState(PayoutState.FAILED);
        } else {
            attempt.setStatus(outcome == PayoutProviderPort.PayoutTransferStatus.PENDING
                    ? PayoutAttemptEntity.STATUS_PENDING
                    : PayoutAttemptEntity.STATUS_UNKNOWN);
            attempt.setFailureReason(failureReason);
            payout.setState(PayoutState.UNKNOWN);
        }

        attempt.setUpdatedAt(now);
        attemptRepository.save(attempt);
        payout.setUpdatedAt(now);
        payoutRepository.save(payout);
        outbox.append(new OutboxEvent(
                UUID.randomUUID(), "payout", payoutId,
                "payouts." + payout.getState().name().toLowerCase(Locale.ROOT),
                "{\"source\":\"" + sourceRef + "\",\"amountPaise\":" + payout.getAmountPaise() + "}", now));
        return toPayoutView(payout);
    }

    private void releasePayoutToAvailableInternal(PayoutRequestEntity payout, String sourceRef, Instant now) {
        List<PayoutAllocationEntity> allocations = payoutAllocationRepository.findByPayoutIdOrderByEarningIdAsc(payout.getId());
        List<EarningsContract.EarningAllocationSlice> slices = allocations.stream()
                .filter(a -> PayoutAllocationEntity.STATE_RESERVED.equals(a.getState()))
                .peek(a -> {
                    a.setState(PayoutAllocationEntity.STATE_RELEASED);
                    a.setUpdatedAt(now);
                    payoutAllocationRepository.save(a);
                })
                .map(a -> new EarningsContract.EarningAllocationSlice(a.getEarningId(), a.getAmountPaise()))
                .toList();
        if (!slices.isEmpty()) {
            earningsContract.releasePayoutAllocation(slices, sourceRef);
        }
    }

    private void acquireListenerLock(UUID listenerId, Instant now) {
        lockRepository.ensureLockRowExists(listenerId, now);
        lockRepository.findByIdForUpdate(listenerId);
    }

    private void requireNoActiveHoldOrSafetyRestriction(UUID listenerId, Instant now) {
        boolean held = holdRepository.findByListenerIdAndActiveTrue(listenerId).stream()
                .anyMatch(h -> h.isEffective(now));
        if (held) {
            throw new ApiProblemException(409, "PAYOUT_HOLD_ACTIVE", "Listener has an active payout hold.");
        }
        if (safetyContract.isRestrictedFromCalling(listenerId, now)) {
            throw new ApiProblemException(409, "SAFETY_RESTRICTION_ACTIVE", "Listener has an active safety restriction.");
        }
    }

    private PayoutProviderPort resolveProvider(String providerName) {
        String key = (providerName == null || providerName.isBlank()) ? "unclassified" : providerName;
        PayoutProviderPort provider = providersByName.get(key);
        if (provider == null) {
            throw new ApiProblemException(422, "UNKNOWN_PAYOUT_PROVIDER", "Requested payout provider is not supported.");
        }
        return provider;
    }

    private record DispatchPlan(
            PayoutViews.PayoutRequestView view,
            boolean shouldDispatch,
            UUID attemptId,
            String provider,
            String destinationToken,
            long amountPaise,
            String attemptIdempotencyKey) {
    }

    private static PayoutViews.BeneficiaryView toBeneficiaryView(PayoutBeneficiaryEntity b) {
        return new PayoutViews.BeneficiaryView(
                b.getId(), b.getListenerId(), b.getProvider(), b.getMaskedDestination(),
                b.getIdentityStatus(), b.getBankUpiStatus(), b.getTaxCheckStatus(),
                b.isFullyVerified(), b.getVerifiedAt(), b.getCreatedAt());
    }

    private static PayoutViews.PayoutTermsView toTermsView(PayoutTermsVersionEntity t, boolean acked) {
        return new PayoutViews.PayoutTermsView(
                t.getId(), t.getVersion(), t.getThresholdPaise(), t.getFrequency(),
                t.getDeductionPolicyRef(), t.getCutoffPolicyRef(), t.getEffectiveAt(), acked);
    }

    private static PayoutViews.PayoutHoldView toHoldView(PayoutHoldEntity h) {
        return new PayoutViews.PayoutHoldView(
                h.getId(), h.getListenerId(), h.getCaseId(), h.getReason(),
                h.getRuleVersion(), h.isActive(), h.getStartsAt(), h.getEndsAt(), h.getCreatedAt());
    }

    private static PayoutViews.PayoutRequestView toPayoutView(PayoutRequestEntity p) {
        return new PayoutViews.PayoutRequestView(
                p.getId(), p.getListenerId(), p.getBeneficiaryId(), p.getAmountPaise(), p.getCurrency(),
                p.getState(), p.getProvider(), p.getLatestTransferRef(), p.getDecisionReason(),
                p.getReserveJournalId(), p.getSettlementJournalId(), p.getReversalJournalId(),
                p.getCreatedAt(), p.getUpdatedAt());
    }
}
