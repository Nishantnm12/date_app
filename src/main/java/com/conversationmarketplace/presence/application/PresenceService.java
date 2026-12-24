package com.conversationmarketplace.presence.application;

import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileContract;
import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileSnapshot;
import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileStatus;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.presence.contracts.PresenceContract;
import com.conversationmarketplace.presence.domain.PresenceRules;
import com.conversationmarketplace.presence.infrastructure.*;
import com.conversationmarketplace.safety.contracts.SafetyContract;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PresenceService implements PresenceContract {
    private final ListenerEligibilityJpaRepository eligibilityRepository;
    private final AvailabilitySlotJpaRepository slotRepository;
    private final RedisPresenceStore redisPresenceStore;
    private final ListenerProfileContract listenerProfileContract;
    private final UserAccountContract userAccountContract;
    private final SafetyContract safetyContract;
    private final EventOutbox outbox;
    private final Clock clock = Clock.systemUTC();

    @PersistenceContext
    private EntityManager entityManager;

    public PresenceService(
            ListenerEligibilityJpaRepository eligibilityRepository,
            AvailabilitySlotJpaRepository slotRepository,
            RedisPresenceStore redisPresenceStore,
            ListenerProfileContract listenerProfileContract,
            UserAccountContract userAccountContract,
            SafetyContract safetyContract,
            EventOutbox outbox) {
        this.eligibilityRepository = eligibilityRepository;
        this.slotRepository = slotRepository;
        this.redisPresenceStore = redisPresenceStore;
        this.listenerProfileContract = listenerProfileContract;
        this.userAccountContract = userAccountContract;
        this.safetyContract = safetyContract;
        this.outbox = outbox;
    }

    @Transactional
    public PresenceViews.AvailabilityView setAvailability(UUID listenerId, boolean available) {
        Instant now = clock.instant();
        if (available) {
            requireApprovedUnrestrictedListener(listenerId, now);
        }
        ListenerEligibilityEntity entity = eligibilityRepository.findByIdForUpdate(listenerId)
                .orElseGet(() -> new ListenerEligibilityEntity(listenerId, false, now));
        if (available && !PresenceRules.hasFreeReservationSlot(
                entity.getActiveReservationSessionId(), entity.getReservationExpiresAt(), now)) {
            throw new ApiProblemException(409, "LISTENER_BUSY", "Listener has an active session reservation.");
        }
        entity.setAvailableIntent(available);
        entity.incrementStatusVersion();
        entity.setUpdatedAt(now);
        eligibilityRepository.save(entity);

        if (available) {
            redisPresenceStore.markOnline(listenerId, entity.getStatusVersion(), now);
        } else {
            redisPresenceStore.markOffline(listenerId);
        }
        return toView(entity, now);
    }

    @Transactional
    public PresenceViews.AvailabilityView heartbeat(UUID listenerId) {
        Instant now = clock.instant();
        requireApprovedUnrestrictedListener(listenerId, now);
        ListenerEligibilityEntity entity = eligibilityRepository.findByIdForUpdate(listenerId)
                .orElseThrow(() -> new ApiProblemException(409, "AVAILABILITY_NOT_ENABLED", "Enable availability before sending heartbeats."));
        if (!entity.isAvailableIntent()) {
            throw new ApiProblemException(409, "AVAILABILITY_NOT_ENABLED", "Enable availability before sending heartbeats.");
        }
        redisPresenceStore.markOnline(listenerId, entity.getStatusVersion(), now);
        return toView(entity, now);
    }

    @Transactional(readOnly = true)
    public PresenceViews.AvailabilityView getAvailability(UUID listenerId) {
        Instant now = clock.instant();
        ListenerEligibilityEntity entity = eligibilityRepository.findById(listenerId)
                .orElse(new ListenerEligibilityEntity(listenerId, false, now));
        return toView(entity, now);
    }

    @Transactional
    public PresenceViews.AvailabilityView adminSetAvailability(UUID actorId, UUID listenerId, boolean available, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Availability action reason is required.");
        }
        Instant now = clock.instant();
        if (available) {
            // Admin action cannot bypass listener approval, suspension, or active safety restriction.
            requireApprovedUnrestrictedListener(listenerId, now);
        }
        ListenerEligibilityEntity entity = eligibilityRepository.findByIdForUpdate(listenerId)
                .orElseGet(() -> new ListenerEligibilityEntity(listenerId, false, now));
        entity.setAvailableIntent(available);
        entity.incrementStatusVersion();
        entity.setUpdatedAt(now);
        eligibilityRepository.save(entity);
        if (!available) {
            redisPresenceStore.markOffline(listenerId);
        }
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "listener_eligibility",
                listenerId,
                "presence.admin_availability_changed",
                "{\"actorId\":\"" + actorId + "\",\"available\":" + available + "}",
                now));
        return toView(entity, now);
    }

    @Transactional(readOnly = true)
    public List<PresenceViews.AvailabilitySlotView> listSlots(UUID listenerId) {
        return slotRepository.findByListenerIdOrderByStartsAtAsc(listenerId).stream()
                .map(s -> new PresenceViews.AvailabilitySlotView(
                        s.getId(), s.getListenerId(), s.getStartsAt(), s.getEndsAt(), s.getTimeZone()))
                .toList();
    }

    @Transactional
    public PresenceViews.AvailabilitySlotView createSlot(UUID listenerId, Instant startsAt, Instant endsAt, String timeZone) {
        requireApprovedUnrestrictedListener(listenerId, clock.instant());
        try {
            PresenceRules.validateSlotWindow(startsAt, endsAt, timeZone);
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Invalid availability slot window or time zone.");
        }
        AvailabilitySlotEntity saved = slotRepository.save(new AvailabilitySlotEntity(
                UUID.randomUUID(), listenerId, startsAt, endsAt, timeZone.trim(), clock.instant()));
        return new PresenceViews.AvailabilitySlotView(
                saved.getId(), saved.getListenerId(), saved.getStartsAt(), saved.getEndsAt(), saved.getTimeZone());
    }

    @Transactional
    public void deleteSlot(UUID listenerId, UUID slotId) {
        AvailabilitySlotEntity slot = slotRepository.findByIdAndListenerId(slotId, listenerId)
                .orElseThrow(() -> new ApiProblemException(404, "AVAILABILITY_SLOT_NOT_FOUND", "Availability slot not found."));
        slotRepository.delete(slot);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isOnlineAndEligible(UUID listenerId, Instant at) {
        return !filterOnlineAndEligible(List.of(listenerId), at).isEmpty();
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> filterOnlineAndEligible(Collection<UUID> candidateListenerIds, Instant at) {
        if (candidateListenerIds == null || candidateListenerIds.isEmpty()) {
            return Set.of();
        }
        Set<UUID> restricted = safetyContract.findRestrictedUserIds(candidateListenerIds, at);
        List<ListenerEligibilityEntity> eligibles = eligibilityRepository
                .findByListenerIdInAndAvailableIntentTrue(candidateListenerIds);
        Set<UUID> result = new HashSet<>();
        for (ListenerEligibilityEntity e : eligibles) {
            UUID id = e.getListenerId();
            if (restricted.contains(id)) {
                continue;
            }
            if (!PresenceRules.hasFreeReservationSlot(e.getActiveReservationSessionId(), e.getReservationExpiresAt(), at)) {
                continue;
            }
            if (!redisPresenceStore.isOnline(id)) {
                continue;
            }
            Optional<ListenerProfileSnapshot> profile = listenerProfileContract.findPublicProfile(id, at);
            if (profile.isEmpty() || profile.get().status() != ListenerProfileStatus.ACTIVE) {
                continue;
            }
            Optional<UserSnapshot> user = userAccountContract.findById(id);
            if (user.isEmpty() || !user.get().isMarketplaceEligible()) {
                continue;
            }
            result.add(id);
        }
        return Set.copyOf(result);
    }

    @Override
    @Transactional
    public boolean tryReserveForMatch(UUID listenerId, UUID matchSessionId, Duration holdDuration, Instant at) {
        Optional<ListenerEligibilityEntity> lockedOpt = eligibilityRepository.findByIdForUpdate(listenerId);
        if (lockedOpt.isEmpty()) {
            return false;
        }
        ListenerEligibilityEntity locked = lockedOpt.get();
        if (entityManager != null) {
            entityManager.refresh(locked, LockModeType.PESSIMISTIC_WRITE);
        }
        if (!locked.isAvailableIntent()) {
            return false;
        }
        if (!PresenceRules.hasFreeReservationSlot(
                locked.getActiveReservationSessionId(), locked.getReservationExpiresAt(), at)) {
            return false;
        }
        if (!redisPresenceStore.isOnline(listenerId)) {
            return false;
        }
        Optional<UserSnapshot> user = userAccountContract.findById(listenerId);
        if (user.isEmpty() || !user.get().isMarketplaceEligible()) {
            return false;
        }
        Optional<ListenerProfileSnapshot> profile = listenerProfileContract.findPublicProfile(listenerId, at);
        if (profile.isEmpty() || profile.get().status() != ListenerProfileStatus.ACTIVE) {
            return false;
        }
        if (safetyContract.isRestrictedFromCalling(listenerId, at)) {
            return false;
        }
        locked.setActiveReservationSessionId(matchSessionId);
        locked.setReservationExpiresAt(at.plus(holdDuration));
        locked.incrementStatusVersion();
        locked.setUpdatedAt(at);
        eligibilityRepository.saveAndFlush(locked);
        return true;
    }

    @Override
    @Transactional
    public void releaseMatchReservation(UUID listenerId, UUID matchSessionId) {
        eligibilityRepository.findByIdForUpdate(listenerId).ifPresent(locked -> {
            if (matchSessionId.equals(locked.getActiveReservationSessionId())) {
                locked.setActiveReservationSessionId(null);
                locked.setReservationExpiresAt(null);
                locked.incrementStatusVersion();
                locked.setUpdatedAt(clock.instant());
                eligibilityRepository.save(locked);
            }
        });
    }

    private void requireApprovedUnrestrictedListener(UUID listenerId, Instant at) {
        UserSnapshot user = userAccountContract.findById(listenerId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (!user.isMarketplaceEligible()) {
            throw new ApiProblemException(403, "ACCOUNT_UNAVAILABLE", "Account is not active.");
        }
        ListenerProfileSnapshot profile = listenerProfileContract.findPublicProfile(listenerId, at)
                .orElseThrow(() -> new ApiProblemException(403, "LISTENER_APPROVAL_REQUIRED", "Approved active listener profile is required."));
        if (profile.status() != ListenerProfileStatus.ACTIVE) {
            throw new ApiProblemException(403, "LISTENER_NOT_ACTIVE", "Listener profile is suspended or inactive.");
        }
        if (safetyContract.isRestrictedFromCalling(listenerId, at)) {
            throw new ApiProblemException(403, "SAFETY_RESTRICTION_ACTIVE", "Listener is currently restricted from receiving calls.");
        }
    }

    private PresenceViews.AvailabilityView toView(ListenerEligibilityEntity entity, Instant now) {
        boolean busy = !PresenceRules.hasFreeReservationSlot(
                entity.getActiveReservationSessionId(), entity.getReservationExpiresAt(), now);
        return new PresenceViews.AvailabilityView(
                entity.getListenerId(),
                entity.isAvailableIntent(),
                redisPresenceStore.isOnline(entity.getListenerId()),
                busy,
                entity.getStatusVersion(),
                entity.getUpdatedAt()
        );
    }
}
