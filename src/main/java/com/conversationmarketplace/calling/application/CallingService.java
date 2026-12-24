package com.conversationmarketplace.calling.application;

import com.conversationmarketplace.calling.contracts.CallSessionState;
import com.conversationmarketplace.calling.contracts.CallingContract;
import com.conversationmarketplace.calling.contracts.SessionEndedEvent;
import com.conversationmarketplace.calling.domain.CallSessionRules;
import com.conversationmarketplace.calling.infrastructure.*;
import com.conversationmarketplace.customer.contracts.CustomerContract;
import com.conversationmarketplace.customer.contracts.CustomerPreferenceSnapshot;
import com.conversationmarketplace.discovery.contracts.DiscoveryContract;
import com.conversationmarketplace.discovery.contracts.PublicListenerCard;
import com.conversationmarketplace.payments.contracts.FundingPort;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.platform.contracts.SensitiveDataProtector;
import com.conversationmarketplace.presence.contracts.PresenceContract;
import com.conversationmarketplace.reporting.contracts.ReportingContract;
import com.conversationmarketplace.rtc.contracts.RtcConnectionEventType;
import com.conversationmarketplace.rtc.contracts.RtcContract;
import com.conversationmarketplace.rtc.contracts.RtcNormalizedConnectionEvent;
import com.conversationmarketplace.safety.contracts.SafetyContract;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
public class CallingService implements CallingContract {
    private static final Duration QUOTE_TTL = Duration.ofSeconds(120);
    private static final Duration RING_TTL = Duration.ofSeconds(30);
    private static final Duration CONNECT_TTL = Duration.ofSeconds(30);
    private static final Duration RECONNECT_GRACE = Duration.ofSeconds(15);
    private static final Duration CALL_HOLD_TTL = Duration.ofMinutes(120);
    private static final long DEFAULT_AUTHORIZED_CEILING_PAISE = 100_000L;

    private final SessionQuoteJpaRepository quoteRepository;
    private final SessionJpaRepository sessionRepository;
    private final ActiveParticipantJpaRepository activeParticipantRepository;
    private final SessionParticipantJpaRepository participantRepository;
    private final SessionEventJpaRepository eventRepository;
    private final BillableIntervalJpaRepository intervalRepository;
    private final RateSnapshotJpaRepository rateSnapshotRepository;
    private final QualityFeedbackJpaRepository feedbackRepository;
    private final UserAccountContract userAccountContract;
    private final CustomerContract customerContract;
    private final DiscoveryContract discoveryContract;
    private final PresenceContract presenceContract;
    private final ReportingContract reportingContract;
    private final SafetyContract safetyContract;
    private final FundingPort fundingPort;
    private final RtcContract rtcContract;
    private final SensitiveDataProtector dataProtector;
    private final EventOutbox outbox;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock = Clock.systemUTC();

    public CallingService(
            SessionQuoteJpaRepository quoteRepository,
            SessionJpaRepository sessionRepository,
            ActiveParticipantJpaRepository activeParticipantRepository,
            SessionParticipantJpaRepository participantRepository,
            SessionEventJpaRepository eventRepository,
            BillableIntervalJpaRepository intervalRepository,
            RateSnapshotJpaRepository rateSnapshotRepository,
            QualityFeedbackJpaRepository feedbackRepository,
            UserAccountContract userAccountContract,
            CustomerContract customerContract,
            DiscoveryContract discoveryContract,
            PresenceContract presenceContract,
            ReportingContract reportingContract,
            SafetyContract safetyContract,
            FundingPort fundingPort,
            RtcContract rtcContract,
            SensitiveDataProtector dataProtector,
            EventOutbox outbox,
            ApplicationEventPublisher eventPublisher) {
        this.quoteRepository = quoteRepository;
        this.sessionRepository = sessionRepository;
        this.activeParticipantRepository = activeParticipantRepository;
        this.participantRepository = participantRepository;
        this.eventRepository = eventRepository;
        this.intervalRepository = intervalRepository;
        this.rateSnapshotRepository = rateSnapshotRepository;
        this.feedbackRepository = feedbackRepository;
        this.userAccountContract = userAccountContract;
        this.customerContract = customerContract;
        this.discoveryContract = discoveryContract;
        this.presenceContract = presenceContract;
        this.reportingContract = reportingContract;
        this.safetyContract = safetyContract;
        this.fundingPort = fundingPort;
        this.rtcContract = rtcContract;
        this.dataProtector = dataProtector;
        this.outbox = outbox;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public CallingViews.SessionQuoteView createQuote(
            UUID customerId,
            UUID listenerId,
            UUID intentId,
            UUID languageId,
            UUID dialectId,
            UUID styleId,
            Long requestedCeilingPaise) {
        UserSnapshot customer = requireEligibleUser(customerId);
        if (!customer.requiredPoliciesAccepted() || !customer.adultStatus().isAdultEligible()) {
            throw new ApiProblemException(403, "CONSENT_AND_ADULT_REQUIRED", "Adult eligibility and current consents are required.");
        }
        if (customerId.equals(listenerId)) {
            throw new ApiProblemException(422, "SELF_CALL_FORBIDDEN", "Cannot call your own account.");
        }
        if (safetyContract.isRestrictedFromCalling(customerId, clock.instant())) {
            throw new ApiProblemException(403, "SAFETY_RESTRICTION_ACTIVE", "Customer account is restricted from calling.");
        }
        Instant now = clock.instant();
        PublicListenerCard card = discoveryContract.findEligibleListener(customerId, listenerId, now)
                .orElseThrow(() -> new ApiProblemException(409, "LISTENER_UNAVAILABLE", "Listener is not currently eligible or available."));
        if (!card.intentIds().contains(intentId) || !card.languageIds().contains(languageId)) {
            throw new ApiProblemException(422, "LISTENER_NOT_QUALIFIED", "Listener is not qualified for the selected intent and language.");
        }

        long ceiling = resolveAuthorizedCeiling(customerId, card.ratePaisePerUnit(), requestedCeilingPaise);
        SessionQuoteEntity quote = quoteRepository.save(new SessionQuoteEntity(
                UUID.randomUUID(),
                customerId,
                listenerId,
                intentId,
                languageId,
                dialectId,
                styleId,
                card.ratePaisePerUnit(),
                card.rateUnitMs(),
                card.currency(),
                "1.0",
                "1.0",
                "1.0",
                ceiling,
                now.plus(QUOTE_TTL),
                now));
        return toQuoteView(quote);
    }

    @Transactional
    public CallingViews.SessionView createSession(UUID customerId, UUID quoteId, String idempotencyKey) {
        UserSnapshot customer = requireEligibleUser(customerId);
        if (!customer.requiredPoliciesAccepted() || !customer.adultStatus().isAdultEligible()) {
            throw new ApiProblemException(403, "CONSENT_AND_ADULT_REQUIRED", "Adult eligibility and current consents are required.");
        }
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ApiProblemException(400, "IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key header is required.");
        }
        String trimmedKey = idempotencyKey.trim();
        String digest = dataProtector.hashSecret(customerId + "|" + quoteId);

        Optional<SessionEntity> existingOpt = sessionRepository.findByCustomerIdAndIdempotencyKey(customerId, trimmedKey);
        if (existingOpt.isPresent()) {
            SessionEntity existing = existingOpt.get();
            if (!existing.getRequestDigest().equals(digest)) {
                throw new ApiProblemException(409, "IDEMPOTENCY_CONFLICT", "Session idempotency key reused with a different quote.");
            }
            return toSessionView(existing);
        }

        Instant now = clock.instant();
        SessionQuoteEntity quote = quoteRepository.findByIdAndCustomerIdForUpdate(quoteId, customerId)
                .orElseThrow(() -> new ApiProblemException(404, "QUOTE_NOT_FOUND", "Session quote not found."));
        if (quote.getConsumedAt() != null) {
            throw new ApiProblemException(409, "QUOTE_ALREADY_CONSUMED", "Session quote has already been used.");
        }
        if (!quote.getExpiresAt().isAfter(now)) {
            throw new ApiProblemException(410, "QUOTE_EXPIRED", "Session quote has expired.");
        }

        UUID listenerId = quote.getListenerId();
        if (reportingContract.isBlockedBetween(customerId, listenerId)) {
            throw new ApiProblemException(403, "BLOCKED_PARTICIPANTS", "Cannot initiate a call with a blocked user.");
        }
        if (safetyContract.isRestrictedFromCalling(customerId, now) || safetyContract.isRestrictedFromCalling(listenerId, now)) {
            throw new ApiProblemException(403, "SAFETY_RESTRICTION_ACTIVE", "Participant has an active safety restriction.");
        }
        discoveryContract.findEligibleListener(customerId, listenerId, now)
                .orElseThrow(() -> new ApiProblemException(409, "LISTENER_UNAVAILABLE", "Listener is no longer available."));

        if (activeParticipantRepository.existsByUserId(customerId) || activeParticipantRepository.existsByUserId(listenerId)) {
            throw new ApiProblemException(409, "PARTICIPANT_BUSY", "Customer or listener is already in an active session.");
        }

        UUID sessionId = UUID.randomUUID();
        if (!presenceContract.tryReserveForMatch(listenerId, sessionId, CALL_HOLD_TTL, now)) {
            throw new ApiProblemException(409, "LISTENER_UNAVAILABLE", "Listener could not be reserved.");
        }

        if (quote.getPaisePerUnit() > 0L) {
            fundingPort.reserveForSession(
                    customerId, sessionId, quote.getAuthorizedLimitPaise(),
                    quote.getBillingPolicyVersion(), now.plus(CALL_HOLD_TTL));
        }

        SessionEntity session = new SessionEntity(
                sessionId,
                quote.getId(),
                customerId,
                listenerId,
                quote.getIntentId(),
                quote.getLanguageId(),
                quote.getDialectId(),
                quote.getStyleId(),
                trimmedKey,
                digest,
                now);
        session.setRoomEpoch(1L);
        sessionRepository.save(session);

        // Deterministic ascending UUID order for active_participants reservation rows (PK(user_id) fence).
        List<ActiveParticipantEntity> participantsToLock = customerId.compareTo(listenerId) <= 0
                ? List.of(
                        new ActiveParticipantEntity(customerId, sessionId, "CUSTOMER", 1L, now),
                        new ActiveParticipantEntity(listenerId, sessionId, "LISTENER", 1L, now))
                : List.of(
                        new ActiveParticipantEntity(listenerId, sessionId, "LISTENER", 1L, now),
                        new ActiveParticipantEntity(customerId, sessionId, "CUSTOMER", 1L, now));
        activeParticipantRepository.saveAllAndFlush(participantsToLock);

        participantRepository.save(new SessionParticipantEntity(UUID.randomUUID(), sessionId, customerId, "CUSTOMER"));
        participantRepository.save(new SessionParticipantEntity(UUID.randomUUID(), sessionId, listenerId, "LISTENER"));

        rateSnapshotRepository.save(new RateSnapshotEntity(
                sessionId,
                "1.0",
                quote.getBillingPolicyVersion(),
                quote.getUnitMs(),
                quote.getPaisePerUnit(),
                "1.0",
                quote.getAuthorizedLimitPaise(),
                quote.getCurrency(),
                now));

        quote.setConsumedAt(now);
        quoteRepository.save(quote);

        reportingContract.recordSessionParticipant(sessionId, customerId, "CUSTOMER");
        reportingContract.recordSessionParticipant(sessionId, listenerId, "LISTENER");

        recordTransition(session, CallSessionState.RINGING, customerId, "API", "created:ringing", now);
        session.setRingDeadline(now.plus(RING_TTL));
        sessionRepository.save(session);

        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "session",
                sessionId,
                "calling.session_ringing",
                "{\"listenerId\":\"" + listenerId + "\"}",
                now));
        return toSessionView(session);
    }

    @Transactional
    public CallingViews.SessionView acceptSession(UUID listenerId, UUID sessionId, Long expectedEpoch) {
        SessionEntity session = sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found."));
        if (!session.getListenerId().equals(listenerId)) {
            throw new ApiProblemException(403, "NOT_ASSIGNED_LISTENER", "Only the assigned listener may accept this session.");
        }
        Instant now = clock.instant();
        if (session.getState() != CallSessionState.RINGING) {
            throw new ApiProblemException(409, "STALE_SESSION_STATE", "Session is no longer ringing.");
        }
        if (expectedEpoch != null && expectedEpoch != session.getRoomEpoch()) {
            throw new ApiProblemException(409, "STALE_SESSION_EPOCH", "Session epoch mismatch.");
        }
        if (session.getRingDeadline() != null && now.isAfter(session.getRingDeadline())) {
            expireRingingInternal(session, now);
            throw new ApiProblemException(409, "RING_DEADLINE_EXPIRED", "Incoming call invitation expired.");
        }
        if (reportingContract.isBlockedBetween(session.getCustomerId(), listenerId)
                || safetyContract.isRestrictedFromCalling(listenerId, now)
                || safetyContract.isRestrictedFromCalling(session.getCustomerId(), now)) {
            failSessionInternal(session, listenerId, "ELIGIBILITY_REVOKED", "CALL_FAILED_ELIGIBILITY", now);
            throw new ApiProblemException(409, "ELIGIBILITY_REVOKED", "Participants are no longer eligible.");
        }

        recordTransition(session, CallSessionState.ACCEPTED, listenerId, "API", "accepted", now);
        rtcContract.provisionAudioOnlyRoom(sessionId, session.getRoomEpoch());
        recordTransition(session, CallSessionState.CONNECTING, listenerId, "SYSTEM", "room_provisioned:connecting", now);
        session.setConnectDeadline(now.plus(CONNECT_TTL));
        sessionRepository.save(session);
        return toSessionView(session);
    }

    @Transactional
    public CallingViews.SessionView declineSession(UUID listenerId, UUID sessionId) {
        SessionEntity session = sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found."));
        if (!session.getListenerId().equals(listenerId)) {
            throw new ApiProblemException(403, "NOT_ASSIGNED_LISTENER", "Only the assigned listener may decline this session.");
        }
        if (session.getState() != CallSessionState.RINGING) {
            throw new ApiProblemException(409, "STALE_SESSION_STATE", "Session is no longer ringing.");
        }
        Instant now = clock.instant();
        cancelBeforeActiveInternal(session, listenerId, "LISTENER_DECLINED", now);
        return toSessionView(session);
    }

    @Transactional
    public CallingViews.SessionView cancelSession(UUID callerId, UUID sessionId) {
        SessionEntity session = sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found."));
        requireParticipant(session, callerId);
        if (session.getState() != CallSessionState.REQUESTED
                && session.getState() != CallSessionState.RINGING
                && session.getState() != CallSessionState.ACCEPTED
                && session.getState() != CallSessionState.CONNECTING) {
            throw new ApiProblemException(409, "CANNOT_CANCEL_ACTIVE_OR_TERMINAL", "Use termination for active calls.");
        }
        Instant now = clock.instant();
        cancelBeforeActiveInternal(session, callerId, "PARTICIPANT_CANCELLED", now);
        return toSessionView(session);
    }

    @Transactional
    public CallingViews.SessionView terminateSession(UUID callerId, UUID sessionId, String reasonOrNull) {
        SessionEntity session = sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found."));
        requireParticipant(session, callerId);
        if (CallSessionRules.isTerminal(session.getState())) {
            return toSessionView(session);
        }
        Instant now = clock.instant();
        if (session.getState() == CallSessionState.ACTIVE || session.getState() == CallSessionState.RECONNECTING) {
            completeSessionInternal(session, callerId,
                    (reasonOrNull == null || reasonOrNull.isBlank()) ? "PARTICIPANT_ENDED" : reasonOrNull.trim(), now);
        } else {
            cancelBeforeActiveInternal(session, callerId, "PARTICIPANT_CANCELLED", now);
        }
        return toSessionView(session);
    }

    @Transactional(readOnly = true)
    public RtcContract.RtcTokenView mintRtcToken(UUID callerId, UUID sessionId) {
        SessionEntity session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found."));
        requireParticipant(session, callerId);
        if (!CallSessionRules.canMintRtcToken(session.getState())) {
            throw new ApiProblemException(409, "RTC_TOKEN_NOT_ALLOWED_IN_STATE",
                    "RTC tokens can only be minted after listener acceptance and before session termination.");
        }
        return rtcContract.mintParticipantToken(sessionId, callerId, session.getRoomEpoch());
    }

    @Transactional
    public void handleRtcConnectionEvent(RtcNormalizedConnectionEvent event) {
        SessionEntity session = sessionRepository.findByIdForUpdate(event.sessionId()).orElse(null);
        if (session == null || event.roomEpoch() != session.getRoomEpoch() || CallSessionRules.isTerminal(session.getState())) {
            return;
        }
        Instant occurredAt = event.occurredAt();
        if (event.eventType() == RtcConnectionEventType.ROOM_CLOSED) {
            if (session.getState() == CallSessionState.ACTIVE || session.getState() == CallSessionState.RECONNECTING) {
                completeSessionInternal(session, null, "RTC_ROOM_CLOSED", occurredAt);
            } else if (session.getState() == CallSessionState.CONNECTING || session.getState() == CallSessionState.ACCEPTED) {
                failSessionInternal(session, null, "RTC_ROOM_CLOSED", "CONNECT_FAILED", occurredAt);
            }
            return;
        }
        if (event.userId() == null) {
            return;
        }
        Optional<SessionParticipantEntity> participantOpt = participantRepository
                .findBySessionIdAndUserId(session.getId(), event.userId());
        if (participantOpt.isEmpty()) {
            // Unexpected third participant: flag incident and terminate for safety.
            outbox.append(new OutboxEvent(
                    UUID.randomUUID(), "session", session.getId(),
                    "calling.unauthorized_rtc_participant", "{\"userId\":\"" + event.userId() + "\"}", clock.instant()));
            failSessionInternal(session, null, "UNAUTHORIZED_PARTICIPANT", "SECURITY_TERMINATED", clock.instant());
            return;
        }

        SessionParticipantEntity participant = participantOpt.get();
        if (event.eventType() == RtcConnectionEventType.PARTICIPANT_JOINED) {
            participant.setConnected(true);
            if (participant.getJoinedAt() == null) {
                participant.setJoinedAt(occurredAt);
            }
            participantRepository.save(participant);

            boolean bothConnected = participantRepository.findBySessionId(session.getId()).stream()
                    .allMatch(SessionParticipantEntity::isConnected);
            if (bothConnected) {
                if (session.getState() == CallSessionState.CONNECTING) {
                    if (session.getConnectedAt() == null) {
                        session.setConnectedAt(occurredAt);
                    }
                    recordTransition(session, CallSessionState.ACTIVE, null, "RTC", "both_connected:" + event.eventId(), occurredAt);
                    intervalRepository.save(new BillableIntervalEntity(
                            UUID.randomUUID(), session.getId(), occurredAt, event.eventId()));
                } else if (session.getState() == CallSessionState.RECONNECTING) {
                    session.setReconnectDeadline(null);
                    recordTransition(session, CallSessionState.ACTIVE, null, "RTC", "reconnected:" + event.eventId(), occurredAt);
                    intervalRepository.save(new BillableIntervalEntity(
                            UUID.randomUUID(), session.getId(), occurredAt, event.eventId()));
                }
                sessionRepository.save(session);
            }
        } else if (event.eventType() == RtcConnectionEventType.PARTICIPANT_LEFT) {
            participant.setConnected(false);
            participant.setLeftAt(occurredAt);
            participantRepository.save(participant);

            intervalRepository.findFirstBySessionIdAndEndAtIsNullOrderByStartAtDesc(session.getId())
                    .ifPresent(iv -> {
                        Instant effectiveEnd = (session.getStopFenceAt() != null && session.getStopFenceAt().isBefore(occurredAt))
                                ? session.getStopFenceAt()
                                : occurredAt;
                        if (!effectiveEnd.isBefore(iv.getStartAt())) {
                            iv.setEndAt(effectiveEnd);
                            iv.setEndEvidenceId(event.eventId());
                            intervalRepository.save(iv);
                        }
                    });
            if (session.getState() == CallSessionState.ACTIVE) {
                session.setReconnectDeadline(occurredAt.plus(RECONNECT_GRACE));
                recordTransition(session, CallSessionState.RECONNECTING, null, "RTC", "reconnecting:" + event.eventId(), occurredAt);
                sessionRepository.save(session);
            }
        }
    }

    @Transactional
    public CallingViews.SessionView enforceBudgetStop(UUID sessionId, String reason) {
        SessionEntity session = sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found."));
        if (CallSessionRules.isTerminal(session.getState())) {
            return toSessionView(session);
        }
        Instant now = clock.instant();
        if (session.getState() == CallSessionState.ACTIVE || session.getState() == CallSessionState.RECONNECTING) {
            completeSessionInternal(session, null, reason, now);
        } else {
            cancelBeforeActiveInternal(session, null, reason, now);
        }
        return toSessionView(session);
    }

    @Transactional
    public int processExpiredDeadlines(Instant now) {
        int count = 0;
        for (SessionEntity s : sessionRepository.findExpiredRinging(CallSessionState.RINGING, now)) {
            expireRingingInternal(s, now);
            count++;
        }
        for (SessionEntity s : sessionRepository.findExpiredConnecting(CallSessionState.CONNECTING, now)) {
            failSessionInternal(s, null, "CONNECT_TIMEOUT", "CONNECT_TIMEOUT", now);
            count++;
        }
        for (SessionEntity s : sessionRepository.findExpiredReconnecting(CallSessionState.RECONNECTING, now)) {
            failSessionInternal(s, null, "RECONNECT_TIMEOUT", "RECONNECT_TIMEOUT", now);
            count++;
        }
        return count;
    }

    @Transactional(readOnly = true)
    public CallingViews.SessionView getSession(UUID callerId, UUID sessionId) {
        SessionEntity session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found."));
        requireParticipant(session, callerId);
        return toSessionView(session);
    }

    @Transactional(readOnly = true)
    public List<CallingViews.SessionView> listMySessions(UUID callerId, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return sessionRepository.findForParticipant(callerId, pageable).stream()
                .map(this::toSessionView)
                .toList();
    }

    @Transactional
    public CallingViews.FeedbackView submitFeedback(UUID callerId, UUID sessionId, int rating, String comment) {
        SessionEntity session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found."));
        requireParticipant(session, callerId);
        if (!CallSessionRules.isTerminal(session.getState())) {
            throw new ApiProblemException(409, "SESSION_NOT_ENDED", "Feedback can only be submitted after the session ends.");
        }
        if (feedbackRepository.findBySessionIdAndAuthorId(sessionId, callerId).isPresent()) {
            throw new ApiProblemException(409, "FEEDBACK_ALREADY_SUBMITTED", "Feedback has already been submitted for this session.");
        }
        QualityFeedbackEntity saved = feedbackRepository.save(new QualityFeedbackEntity(
                UUID.randomUUID(), sessionId, callerId, rating, comment == null ? null : comment.trim(), clock.instant()));
        return new CallingViews.FeedbackView(
                saved.getId(), saved.getSessionId(), saved.getAuthorId(), saved.getRating(), saved.getComment(), saved.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public CallingViews.HeartbeatAckView heartbeat(UUID callerId, UUID sessionId) {
        SessionEntity session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found."));
        requireParticipant(session, callerId);
        return new CallingViews.HeartbeatAckView(
                session.getId(), session.getState(), computeCurrentBillableMs(session), clock.instant());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SessionSettlementInput> findSessionForSettlement(UUID sessionId) {
        Optional<SessionEntity> sessionOpt = sessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty()) {
            return Optional.empty();
        }
        SessionEntity session = sessionOpt.get();
        RateSnapshotEntity rate = rateSnapshotRepository.findById(sessionId).orElse(null);
        if (rate == null) {
            return Optional.empty();
        }
        long billableMs = computeCurrentBillableMs(session);
        String evidenceDigest = dataProtector.hashSecret(
                sessionId + "|" + session.getState() + "|" + billableMs + "|" + rate.getPaisePerUnit() + "|" + rate.getUnitMs());
        return Optional.of(new SessionSettlementInput(
                session.getId(),
                session.getCustomerId(),
                session.getListenerId(),
                session.getState(),
                billableMs,
                rate.getPaisePerUnit(),
                rate.getUnitMs(),
                rate.getAuthorizedLimitPaise(),
                rate.getRateVersion(),
                rate.getBillingPolicyVersion(),
                rate.getSplitPolicyVersion(),
                rate.getCurrency(),
                evidenceDigest));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isParticipant(UUID sessionId, UUID userId) {
        return sessionRepository.findById(sessionId)
                .map(s -> s.getCustomerId().equals(userId) || s.getListenerId().equals(userId))
                .orElse(false);
    }

    @Override
    @Transactional
    public void markSettled(UUID sessionId) {
        SessionEntity session = sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found."));
        if (session.getState() == CallSessionState.SETTLED) {
            return;
        }
        if (session.getState() == CallSessionState.COMPLETED) {
            recordTransition(session, CallSessionState.SETTLED, null, "SYSTEM", "settled", clock.instant());
        }
        session.setSettlementStatus(SessionEntity.SETTLEMENT_SETTLED);
        session.setUpdatedAt(clock.instant());
        sessionRepository.save(session);
    }

    private void expireRingingInternal(SessionEntity session, Instant now) {
        recordTransition(session, CallSessionState.EXPIRED, null, "WATCHDOG", "ring_expired", now);
        finalizeTerminalCleanup(session, "RING_TIMEOUT", "EXPIRED", now, false);
    }

    private void cancelBeforeActiveInternal(SessionEntity session, UUID actorId, String reason, Instant now) {
        recordTransition(session, CallSessionState.CANCELLED, actorId, "API", "cancelled:" + reason, now);
        finalizeTerminalCleanup(session, reason, "CANCELLED", now, true);
    }

    private void failSessionInternal(SessionEntity session, UUID actorId, String reason, String outcome, Instant now) {
        closeOpenInterval(session, now);
        recordTransition(session, CallSessionState.FAILED, actorId, "SYSTEM", "failed:" + reason, now);
        finalizeTerminalCleanup(session, reason, outcome, now, true);
    }

    private void completeSessionInternal(SessionEntity session, UUID actorId, String reason, Instant now) {
        closeOpenInterval(session, now);
        recordTransition(session, CallSessionState.COMPLETED, actorId, "API", "completed:" + reason, now);
        finalizeTerminalCleanup(session, reason, "COMPLETED", now, true);
    }

    private void closeOpenInterval(SessionEntity session, Instant now) {
        intervalRepository.findFirstBySessionIdAndEndAtIsNullOrderByStartAtDesc(session.getId())
                .ifPresent(iv -> {
                    if (!now.isBefore(iv.getStartAt())) {
                        iv.setEndAt(now);
                        intervalRepository.save(iv);
                    }
                });
    }

    private void finalizeTerminalCleanup(
            SessionEntity session, String reason, String outcome, Instant now, boolean closeRtcRoom) {
        session.setStopFenceAt(now);
        session.setEndedAt(now);
        session.setTerminationReason(reason);
        session.setOutcome(outcome);
        session.setUpdatedAt(now);
        sessionRepository.save(session);

        if (closeRtcRoom && session.getRoomEpoch() > 0) {
            rtcContract.closeRoom(session.getId(), session.getRoomEpoch());
        }
        activeParticipantRepository.releaseBySessionAndEpoch(session.getId(), session.getRoomEpoch());
        presenceContract.releaseMatchReservation(session.getListenerId(), session.getId());
        if (session.getState() != CallSessionState.COMPLETED) {
            fundingPort.releaseReservation(session.getId());
        }
        eventPublisher.publishEvent(new SessionEndedEvent(session.getId(), session.getState(), now));
    }

    private void recordTransition(
            SessionEntity session, CallSessionState toState, UUID actorId, String source, String eventKey, Instant now) {
        CallSessionRules.assertTransition(session.getState(), toState);
        int nextSeq = eventRepository.countBySessionId(session.getId()) + 1;
        String from = session.getState().name();
        session.setState(toState);
        session.setUpdatedAt(now);
        eventRepository.save(new SessionEventEntity(
                UUID.randomUUID(), session.getId(), nextSeq, from, toState.name(), actorId, source, eventKey, now));
    }

    private long computeCurrentBillableMs(SessionEntity session) {
        List<CallSessionRules.Interval> intervals = intervalRepository.findBySessionIdOrderByStartAtAsc(session.getId())
                .stream()
                .map(iv -> new CallSessionRules.Interval(iv.getStartAt(), iv.getEndAt()))
                .toList();
        return CallSessionRules.computeBillableMs(session.getState(), intervals);
    }

    private long resolveAuthorizedCeiling(UUID customerId, long paisePerUnit, Long requestedCeilingPaise) {
        if (paisePerUnit == 0L) {
            return 0L;
        }
        long ceiling = requestedCeilingPaise != null && requestedCeilingPaise > 0L
                ? requestedCeilingPaise
                : DEFAULT_AUTHORIZED_CEILING_PAISE;
        Optional<CustomerPreferenceSnapshot> pref = customerContract.findPreferences(customerId);
        if (pref.isPresent() && pref.get().dailySpendLimitPaise() != null) {
            ceiling = Math.min(ceiling, pref.get().dailySpendLimitPaise());
        }
        return ceiling;
    }

    private UserSnapshot requireEligibleUser(UUID userId) {
        UserSnapshot user = userAccountContract.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (!user.isMarketplaceEligible()) {
            throw new ApiProblemException(403, "ACCOUNT_UNAVAILABLE", "Account is not active.");
        }
        return user;
    }

    private static void requireParticipant(SessionEntity session, UUID userId) {
        if (!session.getCustomerId().equals(userId) && !session.getListenerId().equals(userId)) {
            throw new ApiProblemException(404, "SESSION_NOT_FOUND", "Session not found.");
        }
    }

    private CallingViews.SessionQuoteView toQuoteView(SessionQuoteEntity q) {
        return new CallingViews.SessionQuoteView(
                q.getId(), q.getCustomerId(), q.getListenerId(), q.getIntentId(),
                q.getLanguageId(), q.getDialectId(), q.getStyleId(), q.getPaisePerUnit(),
                q.getUnitMs(), q.getCurrency(), q.getBillingPolicyVersion(),
                q.getTaxPolicyVersion(), q.getDisclosureVersion(), q.getAuthorizedLimitPaise(), q.getExpiresAt());
    }

    private CallingViews.SessionView toSessionView(SessionEntity s) {
        RateSnapshotEntity rate = rateSnapshotRepository.findById(s.getId()).orElse(null);
        return new CallingViews.SessionView(
                s.getId(),
                s.getQuoteId(),
                s.getCustomerId(),
                s.getListenerId(),
                s.getIntentId(),
                s.getLanguageId(),
                s.getState(),
                s.getOutcome(),
                s.getRoomEpoch(),
                rate == null ? 0L : rate.getPaisePerUnit(),
                rate == null ? 60_000 : rate.getUnitMs(),
                rate == null ? "INR" : rate.getCurrency(),
                rate == null ? 0L : rate.getAuthorizedLimitPaise(),
                computeCurrentBillableMs(s),
                s.getRequestedAt(),
                s.getRingDeadline(),
                s.getConnectDeadline(),
                s.getReconnectDeadline(),
                s.getConnectedAt(),
                s.getEndedAt(),
                s.getTerminationReason(),
                s.getSettlementStatus());
    }
}
