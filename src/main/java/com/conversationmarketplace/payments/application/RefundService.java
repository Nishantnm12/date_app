package com.conversationmarketplace.payments.application;

import com.conversationmarketplace.ledger.contracts.AccountType;
import com.conversationmarketplace.ledger.contracts.EntrySide;
import com.conversationmarketplace.ledger.contracts.LedgerContract;
import com.conversationmarketplace.payments.contracts.PaymentComplianceGate;
import com.conversationmarketplace.payments.contracts.PaymentProviderPort;
import com.conversationmarketplace.payments.contracts.PaymentsQueryContract;
import com.conversationmarketplace.payments.domain.PaymentFundingRules;
import com.conversationmarketplace.payments.infrastructure.*;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.platform.contracts.SensitiveDataProtector;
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
public class RefundService implements PaymentsQueryContract {
    private final ComplianceApprovalJpaRepository approvalRepository;
    private final PaymentTransactionJpaRepository paymentRepository;
    private final RefundReviewJpaRepository reviewRepository;
    private final RefundJpaRepository refundRepository;
    private final RefundEventJpaRepository refundEventRepository;
    private final Map<String, PaymentProviderPort> providersByName;
    private final LedgerContract ledgerContract;
    private final SensitiveDataProtector dataProtector;
    private final EventOutbox outbox;
    private final TransactionTemplate txTemplate;
    private final Clock clock = Clock.systemUTC();

    public RefundService(
            ComplianceApprovalJpaRepository approvalRepository,
            PaymentTransactionJpaRepository paymentRepository,
            RefundReviewJpaRepository reviewRepository,
            RefundJpaRepository refundRepository,
            RefundEventJpaRepository refundEventRepository,
            List<PaymentProviderPort> providers,
            LedgerContract ledgerContract,
            SensitiveDataProtector dataProtector,
            EventOutbox outbox,
            PlatformTransactionManager txManager) {
        this.approvalRepository = approvalRepository;
        this.paymentRepository = paymentRepository;
        this.reviewRepository = reviewRepository;
        this.refundRepository = refundRepository;
        this.refundEventRepository = refundEventRepository;
        this.providersByName = providers.stream()
                .collect(Collectors.toUnmodifiableMap(PaymentProviderPort::providerName, Function.identity()));
        this.ledgerContract = ledgerContract;
        this.dataProtector = dataProtector;
        this.outbox = outbox;
        this.txTemplate = new TransactionTemplate(txManager);
    }

    @Transactional(readOnly = true)
    public List<PaymentViews.RefundReviewView> listReviews(int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return reviewRepository.findAllByOrderByCreatedAtDesc(pageable).stream()
                .map(RefundService::toReviewView)
                .toList();
    }

    @Transactional
    public PaymentViews.RefundReviewView createReview(UUID actorId, UUID paymentId, long amountPaise, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Refund review reason is required.");
        }
        PaymentTransactionEntity payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ApiProblemException(404, "PAYMENT_NOT_FOUND", "Payment order not found."));
        try {
            PaymentFundingRules.validateCumulativeRefund(payment.getAmountPaise(), 0L, amountPaise);
        } catch (ArithmeticException | IllegalArgumentException ex) {
            throw new ApiProblemException(422, "INVALID_REFUND_AMOUNT", "Refund amount exceeds payment amount.");
        }
        Instant now = clock.instant();
        RefundReviewEntity saved = reviewRepository.save(new RefundReviewEntity(
                UUID.randomUUID(), paymentId, actorId, amountPaise, reason.trim(), now));
        return toReviewView(saved);
    }

    @Transactional
    public PaymentViews.RefundReviewView decideReview(UUID reviewerId, UUID reviewId, boolean approve, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Review decision reason is required.");
        }
        RefundReviewEntity review = reviewRepository.findByIdForUpdate(reviewId)
                .orElseThrow(() -> new ApiProblemException(404, "REFUND_REVIEW_NOT_FOUND", "Refund review not found."));
        if (!RefundReviewEntity.STATUS_PENDING.equals(review.getStatus())) {
            throw new ApiProblemException(409, "REFUND_REVIEW_ALREADY_DECIDED", "Refund review is already finalized.");
        }
        Instant now = clock.instant();
        review.setStatus(approve ? RefundReviewEntity.STATUS_APPROVED : RefundReviewEntity.STATUS_REJECTED);
        review.setReviewerId(reviewerId);
        review.setDecisionReason(reason.trim());
        review.setDecidedAt(now);
        review.setUpdatedAt(now);
        reviewRepository.save(review);
        return toReviewView(review);
    }

    public PaymentViews.RefundView executeRefund(
            UUID actorId,
            UUID paymentId,
            long amountPaise,
            String reason,
            UUID reviewId,
            String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ApiProblemException(400, "IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key header is required.");
        }
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Refund reason is required.");
        }
        String trimmedKey = idempotencyKey.trim();
        String trimmedReason = reason.trim();
        String digest = dataProtector.hashSecret(paymentId + "|" + amountPaise + "|" + reviewId);

        ReservationOutcome reserved = txTemplate.execute(status -> reserveRefundInternal(
                actorId, paymentId, amountPaise, trimmedReason, reviewId, trimmedKey, digest));
        if (reserved == null) {
            throw new IllegalStateException("Refund reservation transaction returned null");
        }
        if (!reserved.shouldCallProvider()) {
            return reserved.view();
        }

        PaymentProviderPort provider = providersByName.get(reserved.provider());
        PaymentProviderPort.ProviderRefundResult result;
        if (provider == null) {
            result = new PaymentProviderPort.ProviderRefundResult(
                    PaymentProviderPort.RefundProviderStatus.FAILED, null);
        } else {
            try {
                result = provider.createRefund(
                        paymentId, reserved.providerPaymentRef(), reserved.refundId(),
                        amountPaise, LedgerContract.CURRENCY_INR, trimmedKey);
            } catch (ApiProblemException ex) {
                throw ex;
            } catch (RuntimeException ex) {
                result = new PaymentProviderPort.ProviderRefundResult(
                        PaymentProviderPort.RefundProviderStatus.UNKNOWN, null);
            }
        }

        PaymentProviderPort.ProviderRefundResult finalResult = result;
        return txTemplate.execute(status -> applyProviderOutcomeInternal(
                reserved.refundId(), actorId, finalResult.status(), finalResult.providerRefundRef(), "provider_execute"));
    }

    @Transactional
    public void applyWebhookRefundOutcome(
            String providerName,
            String providerPaymentRef,
            String providerRefundRef,
            String eventType,
            long amountPaise,
            String eventId) {
        RefundEntity refund = (providerRefundRef != null && !providerRefundRef.isBlank())
                ? refundRepository.findByProviderAndProviderRefundRef(providerName, providerRefundRef).orElse(null)
                : null;
        if (refund == null) {
            PaymentTransactionEntity payment = paymentRepository
                    .findByProviderAndProviderPaymentRef(providerName, providerPaymentRef)
                    .orElseThrow(() -> new ApiProblemException(404, "REFUND_NOT_FOUND", "Refund target not found."));
            refund = refundRepository.findByPaymentId(payment.getId()).stream()
                    .filter(r -> r.getAmountPaise() == amountPaise
                            && (RefundEntity.STATE_PENDING.equals(r.getState())
                                || RefundEntity.STATE_UNKNOWN.equals(r.getState())))
                    .findFirst()
                    .orElseThrow(() -> new ApiProblemException(404, "REFUND_NOT_FOUND", "Matching pending refund not found."));
        }
        if (refund.getAmountPaise() != amountPaise) {
            throw new ApiProblemException(422, "WEBHOOK_AMOUNT_MISMATCH", "Refund webhook amount does not match refund.");
        }
        PaymentProviderPort.RefundProviderStatus outcome = "REFUND_SUCCEEDED".equalsIgnoreCase(eventType)
                ? PaymentProviderPort.RefundProviderStatus.SUCCEEDED
                : PaymentProviderPort.RefundProviderStatus.FAILED;
        applyProviderOutcomeInternal(refund.getId(), null, outcome, providerRefundRef, "webhook:" + eventId);
    }

    private ReservationOutcome reserveRefundInternal(
            UUID actorId,
            UUID paymentId,
            long amountPaise,
            String reason,
            UUID reviewId,
            String idempotencyKey,
            String requestDigest) {
        Instant now = clock.instant();
        requireCollectionApproved(now);

        Optional<RefundEntity> existingOpt = refundRepository.findByIdempotencyKey(idempotencyKey);
        if (existingOpt.isPresent()) {
            RefundEntity existing = existingOpt.get();
            if (!existing.getRequestDigest().equals(requestDigest)) {
                throw new ApiProblemException(409, "IDEMPOTENCY_CONFLICT", "Refund idempotency key reused with a different payload.");
            }
            return new ReservationOutcome(toRefundView(existing), false, existing.getId(), existing.getProvider(), null);
        }

        PaymentTransactionEntity payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ApiProblemException(404, "PAYMENT_NOT_FOUND", "Payment order not found."));
        if (!PaymentTransactionEntity.STATE_CAPTURED.equals(payment.getState())
                && !PaymentTransactionEntity.STATE_REFUNDED.equals(payment.getState())) {
            throw new ApiProblemException(409, "PAYMENT_NOT_REFUNDABLE", "Only captured payments can be refunded.");
        }

        if (reviewId != null) {
            RefundReviewEntity review = reviewRepository.findByIdForUpdate(reviewId)
                    .orElseThrow(() -> new ApiProblemException(404, "REFUND_REVIEW_NOT_FOUND", "Refund review not found."));
            if (!review.getPaymentId().equals(paymentId) || !RefundReviewEntity.STATUS_APPROVED.equals(review.getStatus())) {
                throw new ApiProblemException(409, "REFUND_REVIEW_NOT_APPROVED", "Approved refund review for this payment is required.");
            }
        }

        long reservedOrSucceeded = refundRepository.findByPaymentId(paymentId).stream()
                .filter(r -> !RefundEntity.STATE_FAILED.equals(r.getState()))
                .mapToLong(RefundEntity::getAmountPaise)
                .reduce(0L, Math::addExact);
        try {
            PaymentFundingRules.validateCumulativeRefund(payment.getAmountPaise(), reservedOrSucceeded, amountPaise);
        } catch (ArithmeticException | IllegalArgumentException ex) {
            throw new ApiProblemException(409, "REFUND_LIMIT_EXCEEDED", "Cumulative refunds exceed captured payment amount.");
        }

        RefundEntity refund = refundRepository.save(new RefundEntity(
                UUID.randomUUID(),
                paymentId,
                reviewId,
                payment.getProvider(),
                amountPaise,
                payment.getCurrency(),
                reason,
                idempotencyKey,
                requestDigest,
                actorId,
                now));
        refundEventRepository.save(new RefundEventEntity(
                UUID.randomUUID(), refund.getId(), null, RefundEntity.STATE_PENDING,
                "REFUND_INITIATED", "key:" + idempotencyKey, actorId, now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(), "refund", refund.getId(),
                "payments.refund_initiated", "{\"paymentId\":\"" + paymentId + "\",\"amountPaise\":" + amountPaise + "}", now));
        return new ReservationOutcome(toRefundView(refund), true, refund.getId(), payment.getProvider(), payment.getProviderPaymentRef());
    }

    private PaymentViews.RefundView applyProviderOutcomeInternal(
            UUID refundId,
            UUID actorId,
            PaymentProviderPort.RefundProviderStatus outcome,
            String providerRefundRef,
            String sourceRef) {
        RefundEntity refund = refundRepository.findByIdForUpdate(refundId)
                .orElseThrow(() -> new ApiProblemException(404, "REFUND_NOT_FOUND", "Refund not found."));

        // Confirmed success cannot be reverted by late failure callbacks.
        if (RefundEntity.STATE_SUCCEEDED.equals(refund.getState())) {
            return toRefundView(refund);
        }
        if (RefundEntity.STATE_FAILED.equals(refund.getState()) && outcome == PaymentProviderPort.RefundProviderStatus.FAILED) {
            return toRefundView(refund);
        }

        Instant now = clock.instant();
        String prevState = refund.getState();
        if (providerRefundRef != null && !providerRefundRef.isBlank() && refund.getProviderRefundRef() == null) {
            refund.setProviderRefundRef(providerRefundRef);
        }

        if (outcome == PaymentProviderPort.RefundProviderStatus.SUCCEEDED) {
            PaymentTransactionEntity payment = paymentRepository.findByIdForUpdate(refund.getPaymentId())
                    .orElseThrow(() -> new IllegalStateException("Missing payment for refund " + refundId));
            UUID journalId = postRefundJournal(payment, refund);
            refund.setJournalId(journalId);
            refund.setState(RefundEntity.STATE_SUCCEEDED);

            long succeededTotal = refundRepository.findByPaymentId(payment.getId()).stream()
                    .filter(r -> r.getId().equals(refundId) || RefundEntity.STATE_SUCCEEDED.equals(r.getState()))
                    .mapToLong(RefundEntity::getAmountPaise)
                    .reduce(0L, Math::addExact);
            if (succeededTotal >= payment.getAmountPaise()) {
                payment.setState(PaymentTransactionEntity.STATE_REFUNDED);
                payment.setUpdatedAt(now);
                paymentRepository.save(payment);
            }
        } else if (outcome == PaymentProviderPort.RefundProviderStatus.FAILED) {
            refund.setState(RefundEntity.STATE_FAILED);
        } else {
            refund.setState(RefundEntity.STATE_UNKNOWN);
        }

        refund.setUpdatedAt(now);
        refundRepository.save(refund);
        refundEventRepository.save(new RefundEventEntity(
                UUID.randomUUID(), refund.getId(), prevState, refund.getState(),
                "REFUND_" + refund.getState(), sourceRef, actorId, now));
        return toRefundView(refund);
    }

    private UUID postRefundJournal(PaymentTransactionEntity payment, RefundEntity refund) {
        UUID clearingAcc = ledgerContract.getSystemAccount(LedgerContract.CODE_PROVIDER_CLEARING);
        UUID customerAcc = ledgerContract.getOrCreateUserAccount(
                payment.getUserId(), LedgerContract.CODE_CUSTOMER_UNEARNED, AccountType.LIABILITY, EntrySide.CREDIT);
        long availableCustomer = Math.max(0L, ledgerContract.getNetBalancePaise(customerAcc));
        long customerDebit = Math.min(availableCustomer, refund.getAmountPaise());
        long revenueDebit = Math.subtractExact(refund.getAmountPaise(), customerDebit);

        List<LedgerContract.PostingLine> lines = new ArrayList<>(3);
        if (customerDebit > 0L) {
            lines.add(new LedgerContract.PostingLine(customerAcc, EntrySide.DEBIT, customerDebit));
        }
        if (revenueDebit > 0L) {
            UUID revenueAcc = ledgerContract.getSystemAccount(LedgerContract.CODE_PLATFORM_REVENUE);
            lines.add(new LedgerContract.PostingLine(revenueAcc, EntrySide.DEBIT, revenueDebit));
        }
        lines.add(new LedgerContract.PostingLine(clearingAcc, EntrySide.CREDIT, refund.getAmountPaise()));

        return ledgerContract.postBalancedJournal(new LedgerContract.PostingRequest(
                "PAYMENT_REFUND",
                refund.getId(),
                "refund:" + refund.getId(),
                refund.getCurrency(),
                "Payment refund: " + refund.getReason(),
                lines)).journalId();
    }

    private void requireCollectionApproved(Instant at) {
        boolean approved = approvalRepository.findByScopeAndActiveTrue(PaymentComplianceGate.SCOPE_PAYMENT_COLLECTION)
                .stream()
                .anyMatch(a -> !a.getEffectiveAt().isAfter(at)
                        && (a.getExpiresAt() == null || a.getExpiresAt().isAfter(at)));
        if (!approved) {
            throw new ApiProblemException(503, "PAYMENT_CLASSIFICATION_REQUIRED",
                    "Commercial payment refunds are disabled pending written FR-PAY-002 classification and approval.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReconciliationPaymentView> listProviderPayments(String provider, Instant from, Instant to) {
        return paymentRepository.findByProviderAndCreatedAtBetweenOrderByCreatedAtAsc(provider, from, to).stream()
                .map(p -> new ReconciliationPaymentView(
                        p.getId(), p.getProvider(), p.getProviderPaymentRef(),
                        p.getAmountPaise(), p.getCurrency(), p.getState(), p.getCreatedAt()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReconciliationRefundView> listProviderRefunds(String provider, Instant from, Instant to) {
        return refundRepository.findByProviderAndCreatedAtBetweenOrderByCreatedAtAsc(provider, from, to).stream()
                .map(r -> new ReconciliationRefundView(
                        r.getId(), r.getPaymentId(), r.getProvider(), r.getProviderRefundRef(),
                        r.getAmountPaise(), r.getCurrency(), r.getState(), r.getCreatedAt()))
                .toList();
    }

    private record ReservationOutcome(
            PaymentViews.RefundView view,
            boolean shouldCallProvider,
            UUID refundId,
            String provider,
            String providerPaymentRef) {
    }

    private static PaymentViews.RefundReviewView toReviewView(RefundReviewEntity r) {
        return new PaymentViews.RefundReviewView(
                r.getId(), r.getPaymentId(), r.getRequestedBy(), r.getAmountPaise(), r.getReason(),
                r.getStatus(), r.getReviewerId(), r.getDecisionReason(), r.getDecidedAt(), r.getCreatedAt());
    }

    private static PaymentViews.RefundView toRefundView(RefundEntity r) {
        return new PaymentViews.RefundView(
                r.getId(), r.getPaymentId(), r.getReviewId(), r.getProvider(), r.getProviderRefundRef(),
                r.getAmountPaise(), r.getCurrency(), r.getState(), r.getReason(), r.getJournalId(),
                r.getCreatedAt(), r.getUpdatedAt());
    }
}
