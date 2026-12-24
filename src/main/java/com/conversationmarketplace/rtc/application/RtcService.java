package com.conversationmarketplace.rtc.application;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.platform.contracts.SensitiveDataProtector;
import com.conversationmarketplace.rtc.contracts.*;
import com.conversationmarketplace.rtc.domain.RtcRoomRules;
import com.conversationmarketplace.rtc.infrastructure.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RtcService implements RtcContract {
    private static final Duration TOKEN_TTL = Duration.ofSeconds(120);

    private final RtcRoomJpaRepository roomRepository;
    private final RtcProviderEventJpaRepository eventRepository;
    private final RtcConnectionJpaRepository connectionRepository;
    private final Map<String, RtcProviderPort> providersByName;
    private final RtcProviderPort defaultProvider;
    private final SensitiveDataProtector dataProtector;
    private final EventOutbox outbox;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final Clock clock = Clock.systemUTC();

    public RtcService(
            RtcRoomJpaRepository roomRepository,
            RtcProviderEventJpaRepository eventRepository,
            RtcConnectionJpaRepository connectionRepository,
            List<RtcProviderPort> providers,
            SensitiveDataProtector dataProtector,
            EventOutbox outbox,
            ApplicationEventPublisher eventPublisher,
            ObjectMapper objectMapper) {
        this.roomRepository = roomRepository;
        this.eventRepository = eventRepository;
        this.connectionRepository = connectionRepository;
        this.providersByName = providers.stream()
                .collect(Collectors.toUnmodifiableMap(RtcProviderPort::providerName, Function.identity()));
        this.defaultProvider = providers.stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("No RtcProviderPort configured"));
        this.dataProtector = dataProtector;
        this.outbox = outbox;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
    }

    public record RtcWebhookPayload(
            String eventId,
            String providerRoomId,
            long roomEpoch,
            UUID userId,
            long connectionEpoch,
            RtcConnectionEventType eventType,
            Instant occurredAt
    ) {
    }

    public record WebhookAck(String provider, String eventId, String status) {
    }

    @Override
    @Transactional
    public RtcRoomView provisionAudioOnlyRoom(UUID sessionId, long epoch) {
        Optional<RtcRoomEntity> existing = roomRepository.findBySessionId(sessionId);
        if (existing.isPresent()) {
            return toRoomView(existing.get());
        }
        String providerRoomId = defaultProvider.createAudioOnlyRoom(sessionId, epoch);
        RtcRoomEntity saved = roomRepository.save(new RtcRoomEntity(
                UUID.randomUUID(), sessionId, defaultProvider.providerName(), providerRoomId, epoch, clock.instant()));
        RtcRoomRules.assertAudioOnlyNoRecording(saved.isAudioOnly(), saved.isRecordingEnabled());
        return toRoomView(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public RtcTokenView mintParticipantToken(UUID sessionId, UUID userId, long epoch) {
        RtcRoomEntity room = roomRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new ApiProblemException(409, "RTC_ROOM_NOT_PROVISIONED", "RTC room is not provisioned."));
        if (!RtcRoomRules.canMintToken(room.getStatus(), room.getEpoch(), epoch)) {
            throw new ApiProblemException(409, "RTC_ROOM_CLOSED_OR_STALE", "RTC room is closed or epoch is stale.");
        }
        RtcProviderPort provider = providersByName.getOrDefault(room.getProvider(), defaultProvider);
        Instant expiresAt = clock.instant().plus(TOKEN_TTL);
        String token = provider.mintAudioOnlyToken(room.getProviderRoomId(), userId, room.getEpoch(), expiresAt);
        return new RtcTokenView(
                sessionId,
                room.getProviderRoomId(),
                room.getEpoch(),
                userId,
                token,
                true,
                false,
                false,
                false,
                expiresAt);
    }

    @Override
    @Transactional
    public void closeRoom(UUID sessionId, long epoch) {
        roomRepository.findBySessionId(sessionId).ifPresent(room -> {
            if (room.getEpoch() == epoch && !RtcRoomEntity.STATUS_CLOSED.equals(room.getStatus())) {
                room.setStatus(RtcRoomEntity.STATUS_CLOSED);
                room.setClosedAt(clock.instant());
                roomRepository.save(room);
                RtcProviderPort provider = providersByName.getOrDefault(room.getProvider(), defaultProvider);
                provider.closeProviderRoom(room.getProviderRoomId(), room.getEpoch());
            }
        });
    }

    @Transactional
    public WebhookAck processWebhook(String providerName, String signature, String rawBody) {
        RtcProviderPort provider = providersByName.get(providerName);
        if (provider == null || !provider.verifyWebhookSignature(rawBody, signature)) {
            throw new ApiProblemException(401, "INVALID_WEBHOOK_SIGNATURE", "RTC webhook signature verification failed.");
        }
        RtcWebhookPayload payload;
        try {
            payload = objectMapper.readValue(rawBody, RtcWebhookPayload.class);
        } catch (Exception ex) {
            throw new ApiProblemException(400, "BAD_REQUEST", "Malformed RTC webhook payload.");
        }
        if (payload.eventId() == null || payload.eventId().isBlank()
                || payload.providerRoomId() == null || payload.providerRoomId().isBlank()
                || payload.eventType() == null || payload.occurredAt() == null) {
            throw new ApiProblemException(400, "BAD_REQUEST", "Missing required RTC webhook fields.");
        }

        String digest = dataProtector.hashSecret(rawBody);
        Optional<RtcProviderEventEntity> dupOpt = eventRepository.findByProviderAndEventId(providerName, payload.eventId());
        if (dupOpt.isPresent()) {
            if (!dupOpt.get().getPayloadDigest().equals(digest)) {
                throw new ApiProblemException(409, "WEBHOOK_PAYLOAD_CONFLICT", "Duplicate RTC event ID with mismatched payload.");
            }
            return new WebhookAck(providerName, payload.eventId(), "DUPLICATE");
        }

        RtcRoomEntity room = roomRepository.findByProviderAndProviderRoomId(providerName, payload.providerRoomId())
                .orElseThrow(() -> new ApiProblemException(404, "RTC_ROOM_NOT_FOUND", "RTC room reference not found."));

        Instant now = clock.instant();
        if (room.getEpoch() != payload.roomEpoch()) {
            eventRepository.save(new RtcProviderEventEntity(
                    UUID.randomUUID(), providerName, payload.eventId(), room.getId(),
                    payload.userId() == null ? null : payload.userId().toString(),
                    payload.eventType(), payload.occurredAt(), now, "VERIFIED", digest, "REJECTED"));
            return new WebhookAck(providerName, payload.eventId(), "STALE_EPOCH_IGNORED");
        }

        RtcProviderEventEntity savedEvent = eventRepository.save(new RtcProviderEventEntity(
                UUID.randomUUID(), providerName, payload.eventId(), room.getId(),
                payload.userId() == null ? null : payload.userId().toString(),
                payload.eventType(), payload.occurredAt(), now, "VERIFIED", digest, "PROCESSED"));

        if (payload.eventType() == RtcConnectionEventType.RECORDING_ATTEMPTED) {
            room.setStatus(RtcRoomEntity.STATUS_CLOSED);
            room.setClosedAt(now);
            roomRepository.save(room);
            outbox.append(new OutboxEvent(
                    UUID.randomUUID(),
                    "rtc_room",
                    room.getId(),
                    "rtc.unexpected_recording_attempt",
                    "{\"sessionId\":\"" + room.getSessionId() + "\"}",
                    now));
            eventPublisher.publishEvent(new RtcNormalizedConnectionEvent(
                    savedEvent.getId(), room.getSessionId(), room.getEpoch(),
                    payload.userId(), payload.connectionEpoch(), RtcConnectionEventType.ROOM_CLOSED, payload.occurredAt()));
            return new WebhookAck(providerName, payload.eventId(), "RECORDING_BLOCKED_ROOM_CLOSED");
        }

        if (payload.eventType() == RtcConnectionEventType.PARTICIPANT_JOINED) {
            if (payload.userId() == null || payload.connectionEpoch() <= 0) {
                throw new ApiProblemException(400, "BAD_REQUEST", "Participant join requires userId and positive connectionEpoch.");
            }
            if (connectionRepository.findByRoomIdAndUserIdAndConnectionEpoch(
                    room.getId(), payload.userId(), payload.connectionEpoch()).isEmpty()) {
                connectionRepository.save(new RtcConnectionEntity(
                        UUID.randomUUID(), room.getId(), payload.userId(), payload.connectionEpoch(), payload.occurredAt()));
            }
        } else if (payload.eventType() == RtcConnectionEventType.PARTICIPANT_LEFT) {
            if (payload.userId() == null || payload.connectionEpoch() <= 0) {
                throw new ApiProblemException(400, "BAD_REQUEST", "Participant leave requires userId and positive connectionEpoch.");
            }
            connectionRepository.findByRoomIdAndUserIdAndConnectionEpoch(
                    room.getId(), payload.userId(), payload.connectionEpoch()).ifPresent(conn -> {
                if (conn.getLeftAt() == null && RtcRoomRules.isValidConnectionWindow(conn.getJoinedAt(), payload.occurredAt())) {
                    conn.setLeftAt(payload.occurredAt());
                    connectionRepository.save(conn);
                }
            });
        } else if (payload.eventType() == RtcConnectionEventType.ROOM_CLOSED) {
            if (!RtcRoomEntity.STATUS_CLOSED.equals(room.getStatus())) {
                room.setStatus(RtcRoomEntity.STATUS_CLOSED);
                room.setClosedAt(payload.occurredAt());
                roomRepository.save(room);
            }
        }

        eventPublisher.publishEvent(new RtcNormalizedConnectionEvent(
                savedEvent.getId(),
                room.getSessionId(),
                room.getEpoch(),
                payload.userId(),
                payload.connectionEpoch(),
                payload.eventType(),
                payload.occurredAt()));
        return new WebhookAck(providerName, payload.eventId(), "PROCESSED");
    }

    private static RtcRoomView toRoomView(RtcRoomEntity r) {
        return new RtcRoomView(
                r.getId(), r.getSessionId(), r.getProvider(), r.getProviderRoomId(),
                r.getEpoch(), r.isAudioOnly(), r.isRecordingEnabled(), r.getStatus());
    }
}
