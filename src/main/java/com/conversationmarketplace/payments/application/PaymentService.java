package com.conversationmarketplace.payments.application;

import com.conversationmarketplace.ledger.contracts.AccountType;
import com.conversationmarketplace.ledger.contracts.EntrySide;
import com.conversationmarketplace.ledger.contracts.LedgerContract;
import com.conversationmarketplace.payments.contracts.FundingPort;
import com.conversationmarketplace.payments.contracts.PaymentComplianceGate;
import com.conversationmarketplace.payments.contracts.PaymentProviderPort;
import com.conversationmarketplace.payments.domain.PaymentFundingRules;
import com.conversationmarketplace.payments.infrastructure.*;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.platform.contracts.SensitiveDataProtector;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PaymentService implements PaymentComplianceGate, FundingPort {
    private final ComplianceApprovalJpaRepository approvalRepository;
    private final PaymentTransactionJpaRepository paymentRepository;
    private final PaymentEventJpaRepository paymentEventRepository;
    private final FundingReservationJpaRepository reservationRepository;
    private final SpendingFenceJpaRepository fenceRepository;
    private final InboxEventJpaRepository inboxRepository;
    private final Map<String, PaymentProviderPort> providersByName;
    private final LedgerContract ledgerContract;
    private final SensitiveDataProtector dataProtector;
    private final EventOutbox outbox;
    private final RefundService refundService;
    private final ObjectMapper objectMapper;
    private final Clock clock = Clock.systemUTC();

    public PaymentService(
            ComplianceApprovalJpaRepository approvalRepository,
            PaymentTransactionJpaRepository paymentRepository,
            PaymentEventJpaRepository paymentEventRepository,
            FundingReservationJpaRepository reservationRepository,
            SpendingFenceJpaRepository fenceRepository,
            InboxEventJpaRepository inboxRepository,
            List<PaymentProviderPort> providers,
            LedgerContract ledgerContract,
            SensitiveDataProtector dataProtector,
            EventOutbox outbox,
            RefundService refundService,
            ObjectMapper objectMapper) {
        this.approvalRepository = approvalRepository;
        this.paymentRepository = paymentRepository;
        this.paymentEventRepository = paymentEventRepository;
        this.reservationRepository = reservationRepository;
        this.fenceRepository = fenceRepository;
        this.inboxRepository = inboxRepository;
        this.providersByName = providers.stream()
                .collect(Collectors.toUnmodifiableMap(PaymentProviderPort::providerName, Function.identity()));
        this.ledgerContract = ledgerContract;
        this.dataProtector = dataProtector;
        this.outbox = outbox;
        this.refundService = refundService;
        this.objectMapper = objectMapper;
    }

    public record PaymentWebhookPayload(
            String eventId,
            String providerPaymentRef,
            String providerRefundRef,
            String eventType,
            long amountPaise,
            String currency
    ) {
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isScopeApproved(String scope, Instant at) {
        return approvalRepository.findByScopeAndActiveTrue(scope).stream()
                .anyMatch(a -> !a.getEffectiveAt().isAfter(at)
                        && (a.getExpiresAt() == null || a.getExpiresAt().isAfter(at)));
    }

    @Override
    @Transactional(readOnly = true)
    public void requireScopeApproved(String scope, Instant at) {
        if (!isScopeApproved(scope, at)) {
            throw new ApiProblemException(503, "PAYMENT_CLASSIFICATION_REQUIRED",
                    "Commercial payment operations are disabled pending written FR-PAY-002 classification and approval.");
        }
    }

    @Transactional
    public PaymentViews.PaymentOrderView createOrder(
            UUID userId,
            String providerName,
            long amountPaise,
            String idempotencyKey) {
        Instant now = clock.instant();
        requireScopeApproved(SCOPE_PAYMENT_COLLECTION, now);
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ApiProblemException(400, "IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key header is required.");
        }
        try {
            PaymentFundingRules.validateOrderAmount(amountPaise);
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Payment order amount must be positive.");
        }
        PaymentProviderPort provider = resolveProvider(providerName);
        String trimmedKey = idempotencyKey.trim();
        String requestDigest = dataProtector.hashSecret(userId + "|" + provider.providerName() + "|" + amountPaise + "|INR");

        Optional<PaymentTransactionEntity> existingOpt = paymentRepository
                .findByUserIdAndIdempotencyKey(userId, trimmedKey);
        if (existingOpt.isPresent()) {
            PaymentTransactionEntity existing = existingOpt.get();
            if (!existing.getRequestDigest().equals(requestDigest)) {
                throw new ApiProblemException(409, "IDEMPOTENCY_CONFLICT", "Idempotency key reused with a different payload.");
            }
            return toOrderView(existing);
        }

        UUID paymentId = UUID.randomUUID();
        var providerResult = provider.createOrder(userId, paymentId, amountPaise, LedgerContract.CURRENCY_INR, trimmedKey);
        PaymentTransactionEntity saved = paymentRepository.save(new PaymentTransactionEntity(
                paymentId,
                userId,
                provider.providerName(),
                providerResult.providerPaymentRef(),
                amountPaise,
                LedgerContract.CURRENCY_INR,
                trimmedKey,
                requestDigest,
                now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "payment",
                saved.getId(),
                "payments.order_created",
                "{\"amountPaise\":" + amountPaise + "}",
                now));
        return toOrderView(saved);
    }

    @Transactional(readOnly = true)
    public List<PaymentViews.PaymentOrderView> listMyPayments(UUID userId) {
        return paymentRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toOrderView)
                .toList();
    }

    @Transactional(readOnly = true)
    public PaymentViews.PaymentOrderView getMyPayment(UUID userId, UUID paymentId) {
        PaymentTransactionEntity entity = paymentRepository.findByIdAndUserId(paymentId, userId)
                .orElseThrow(() -> new ApiProblemException(404, "PAYMENT_NOT_FOUND", "Payment order not found."));
        return toOrderView(entity);
    }

    @Transactional
    public PaymentViews.WebhookAckView processWebhook(String providerName, String signature, String rawBody) {
        PaymentProviderPort provider = providersByName.get(providerName);
        if (provider == null || !provider.verifyWebhookSignature(rawBody, signature)) {
            throw new ApiProblemException(401, "INVALID_WEBHOOK_SIGNATURE", "Payment webhook signature verification failed.");
        }
        Instant now = clock.instant();
        requireScopeApproved(SCOPE_PAYMENT_COLLECTION, now);

        PaymentWebhookPayload payload;
        try {
            payload = objectMapper.readValue(rawBody, PaymentWebhookPayload.class);
        } catch (Exception ex) {
            throw new ApiProblemException(400, "BAD_REQUEST", "Malformed payment webhook payload.");
        }
        if (payload.eventId() == null || payload.eventId().isBlank()
                || payload.providerPaymentRef() == null || payload.providerPaymentRef().isBlank()
                || payload.eventType() == null || payload.eventType().isBlank()) {
            throw new ApiProblemException(400, "BAD_REQUEST", "Missing required payment webhook fields.");
        }

        String payloadDigest = dataProtector.hashSecret(rawBody);
        Optional<InboxEventEntity> existingInbox = inboxRepository.findByProviderAndEventId(providerName, payload.eventId());
        if (existingInbox.isPresent()) {
            if (!existingInbox.get().getPayloadDigest().equals(payloadDigest)) {
                throw new ApiProblemException(409, "WEBHOOK_PAYLOAD_CONFLICT", "Duplicate webhook event ID with mismatched payload.");
            }
            return new PaymentViews.WebhookAckView(providerName, payload.eventId(), "DUPLICATE_IGNORED");
        }

        InboxEventEntity inbox = inboxRepository.save(new InboxEventEntity(
                UUID.randomUUID(), providerName, payload.eventId(), payloadDigest, InboxEventEntity.STATUS_RECEIVED, now));

        PaymentTransactionEntity payment = paymentRepository
                .findByProviderAndProviderPaymentRef(providerName, payload.providerPaymentRef())
                .orElseThrow(() -> new ApiProblemException(404, "PAYMENT_NOT_FOUND", "Payment reference not found."));

        boolean isRefundWebhook = "REFUND_SUCCEEDED".equalsIgnoreCase(payload.eventType())
                || "REFUND_FAILED".equalsIgnoreCase(payload.eventType());
        if (!payment.getCurrency().equals(payload.currency())
                || (!isRefundWebhook && payload.amountPaise() != payment.getAmountPaise())
                || (isRefundWebhook && (payload.amountPaise() <= 0L || payload.amountPaise() > payment.getAmountPaise()))) {
            inbox.setStatus(InboxEventEntity.STATUS_REJECTED);
            inboxRepository.save(inbox);
            throw new ApiProblemException(422, "WEBHOOK_AMOUNT_MISMATCH", "Webhook amount or currency does not match payment order.");
        }

        paymentEventRepository.save(new PaymentEventEntity(
                UUID.randomUUID(), payment.getId(), providerName, payload.eventId(), payloadDigest, payload.eventType(), now));

        if ("CAPTURED".equalsIgnoreCase(payload.eventType())
                && !PaymentTransactionEntity.STATE_CAPTURED.equals(payment.getState())) {
            payment.setState(PaymentTransactionEntity.STATE_CAPTURED);
            payment.setUpdatedAt(now);
            paymentRepository.save(payment);

            UUID clearingAcc = ledgerContract.getSystemAccount(LedgerContract.CODE_PROVIDER_CLEARING);
            UUID customerAcc = ledgerContract.getOrCreateUserAccount(
                    payment.getUserId(), LedgerContract.CODE_CUSTOMER_UNEARNED, AccountType.LIABILITY, EntrySide.CREDIT);
            ledgerContract.postBalancedJournal(new LedgerContract.PostingRequest(
                    "PAYMENT_CAPTURE",
                    payment.getId(),
                    "payment:" + payment.getId() + ":capture",
                    LedgerContract.CURRENCY_INR,
                    "Verified payment capture",
                    List.of(
                            new LedgerContract.PostingLine(clearingAcc, EntrySide.DEBIT, payment.getAmountPaise()),
                            new LedgerContract.PostingLine(customerAcc, EntrySide.CREDIT, payment.getAmountPaise())
                    )));
        } else if ("FAILED".equalsIgnoreCase(payload.eventType())
                && PaymentTransactionEntity.STATE_INITIATED.equals(payment.getState())) {
            payment.setState(PaymentTransactionEntity.STATE_FAILED);
            payment.setUpdatedAt(now);
            paymentRepository.save(payment);
        } else if ("REFUND_SUCCEEDED".equalsIgnoreCase(payload.eventType())
                || "REFUND_FAILED".equalsIgnoreCase(payload.eventType())) {
            refundService.applyWebhookRefundOutcome(
                    providerName,
                    payload.providerPaymentRef(),
                    payload.providerRefundRef(),
                    payload.eventType(),
                    payload.amountPaise(),
                    payload.eventId());
        }

        inbox.setStatus(InboxEventEntity.STATUS_PROCESSED);
        inboxRepository.save(inbox);
        return new PaymentViews.WebhookAckView(providerName, payload.eventId(), "PROCESSED");
    }

    @Override
    @Transactional
    public FundingReservationView reserveForSession(
            UUID userId,
            UUID sessionId,
            long ceilingPaise,
            String policyVersion,
            Instant expiresAt) {
        Instant now = clock.instant();
        requireScopeApproved(SCOPE_PAYMENT_COLLECTION, now);
        if (ceilingPaise < 0L) {
            throw new ApiProblemException(422, "NEGATIVE_CEILING_FORBIDDEN", "Funding ceiling must be non-negative.");
        }
        Optional<FundingReservationEntity> existing = reservationRepository.findBySessionIdForUpdate(sessionId);
        if (existing.isPresent()) {
            return toReservationView(existing.get());
        }
        FundingReservationEntity saved = reservationRepository.save(new FundingReservationEntity(
                UUID.randomUUID(), sessionId, userId, "auth:" + sessionId, ceilingPaise, expiresAt, now));
        fenceRepository.save(new SpendingFenceEntity(sessionId, ceilingPaise, policyVersion, now));
        return toReservationView(saved);
    }

    @Override
    @Transactional
    public FundingReservationView consumeAndRelease(UUID sessionId, long chargePaise) {
        FundingReservationEntity res = reservationRepository.findBySessionIdForUpdate(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "FUNDING_RESERVATION_NOT_FOUND", "Session funding reservation not found."));
        if (FundingReservationEntity.STATE_CONSUMED.equals(res.getState())) {
            return toReservationView(res);
        }
        long bounded = PaymentFundingRules.boundChargeByFence(chargePaise, res.getCeilingPaise());
        long released = res.getCeilingPaise() - bounded;
        res.setConsumedPaise(bounded);
        res.setReleasedPaise(released);
        res.setState(FundingReservationEntity.STATE_CONSUMED);
        res.setUpdatedAt(clock.instant());
        reservationRepository.save(res);
        return toReservationView(res);
    }

    @Override
    @Transactional
    public void releaseReservation(UUID sessionId) {
        reservationRepository.findBySessionIdForUpdate(sessionId).ifPresent(res -> {
            if (FundingReservationEntity.STATE_RESERVED.equals(res.getState())) {
                res.setReleasedPaise(res.getCeilingPaise());
                res.setState(FundingReservationEntity.STATE_RELEASED);
                res.setUpdatedAt(clock.instant());
                reservationRepository.save(res);
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public long maxAllowedChargePaise(UUID sessionId) {
        return reservationRepository.findBySessionId(sessionId)
                .map(r -> PaymentFundingRules.remainingCeiling(r.getCeilingPaise(), r.getConsumedPaise(), r.getReleasedPaise()))
                .orElse(0L);
    }

    private PaymentProviderPort resolveProvider(String providerName) {
        String key = (providerName == null || providerName.isBlank()) ? "unclassified" : providerName;
        PaymentProviderPort port = providersByName.get(key);
        if (port == null) {
            throw new ApiProblemException(422, "UNKNOWN_PAYMENT_PROVIDER", "Requested payment provider is not supported.");
        }
        return port;
    }

    private PaymentViews.PaymentOrderView toOrderView(PaymentTransactionEntity p) {
        return new PaymentViews.PaymentOrderView(
                p.getId(), p.getUserId(), p.getProvider(), p.getProviderPaymentRef(),
                p.getAmountPaise(), p.getCurrency(), p.getState(), p.getCreatedAt(), p.getUpdatedAt());
    }

    private FundingReservationView toReservationView(FundingReservationEntity r) {
        return new FundingReservationView(
                r.getId(), r.getSessionId(), r.getUserId(), r.getCeilingPaise(),
                r.getConsumedPaise(), r.getReleasedPaise(), r.getState(), r.getExpiresAt());
    }
}
