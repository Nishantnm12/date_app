package com.conversationmarketplace.safety.application;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.safety.contracts.*;
import com.conversationmarketplace.safety.domain.SafetyRestrictionRules;
import com.conversationmarketplace.safety.infrastructure.RestrictionEntity;
import com.conversationmarketplace.safety.infrastructure.RestrictionJpaRepository;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SafetyService implements SafetyContract {
    private final RestrictionJpaRepository restrictionRepository;
    private final UserAccountContract userAccountContract;
    private final EventOutbox outbox;
    private final Clock clock = Clock.systemUTC();

    public SafetyService(
            RestrictionJpaRepository restrictionRepository,
            UserAccountContract userAccountContract,
            EventOutbox outbox) {
        this.restrictionRepository = restrictionRepository;
        this.userAccountContract = userAccountContract;
        this.outbox = outbox;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isRestrictedFromCalling(UUID userId, Instant at) {
        return restrictionRepository.findByUserIdAndStatus(userId, RestrictionStatus.ACTIVE).stream()
                .anyMatch(r -> SafetyRestrictionRules.isEffectiveCallingBlock(
                        r.getScope(), r.getStatus(), r.getStartsAt(), r.getEndsAt(), at));
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> findRestrictedUserIds(Collection<UUID> userIds, Instant at) {
        if (userIds == null || userIds.isEmpty()) {
            return Set.of();
        }
        return restrictionRepository.findByUserIdInAndStatus(userIds, RestrictionStatus.ACTIVE).stream()
                .filter(r -> SafetyRestrictionRules.isEffectiveCallingBlock(
                        r.getScope(), r.getStatus(), r.getStartsAt(), r.getEndsAt(), at))
                .map(RestrictionEntity::getUserId)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    @Transactional
    public RestrictionView applyRestriction(
            UUID actorId,
            UUID targetUserId,
            RestrictionScope scope,
            Instant endsAtOrNull,
            String reason) {
        userAccountContract.findById(targetUserId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "Target user not found."));
        Instant now = clock.instant();
        try {
            SafetyRestrictionRules.validateApply(actorId, targetUserId, scope, now, endsAtOrNull, reason);
        } catch (IllegalArgumentException ex) {
            int status = "SELF_RESTRICTION_FORBIDDEN".equals(ex.getMessage()) ? 403 : 422;
            throw new ApiProblemException(status, ex.getMessage(), "Invalid safety restriction request.");
        }
        RestrictionEntity saved = restrictionRepository.save(new RestrictionEntity(
                UUID.randomUUID(), targetUserId, scope, reason.trim(), actorId, now, endsAtOrNull, now));
        if (SafetyRestrictionRules.suspendsAccount(scope)) {
            userAccountContract.suspendUserAccount(targetUserId, reason.trim());
        }
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "restriction",
                saved.getId(),
                "safety.restriction_applied",
                "{\"scope\":\"" + scope.name() + "\",\"userId\":\"" + targetUserId + "\"}",
                now));
        return toView(saved, now);
    }

    @Override
    @Transactional
    public RestrictionView liftRestriction(UUID actorId, UUID restrictionId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Lift reason is required.");
        }
        RestrictionEntity entity = restrictionRepository.findById(restrictionId)
                .orElseThrow(() -> new ApiProblemException(404, "RESTRICTION_NOT_FOUND", "Restriction not found."));
        if (entity.getScope() == RestrictionScope.PERMANENT_BAN) {
            throw new ApiProblemException(409, "PERMANENT_BAN_REQUIRES_APPEAL", "Permanent bans require the formal appeal workflow.");
        }
        if (entity.getStatus() != RestrictionStatus.ACTIVE) {
            throw new ApiProblemException(409, "RESTRICTION_NOT_ACTIVE", "Restriction is no longer active.");
        }
        Instant now = clock.instant();
        entity.setStatus(RestrictionStatus.LIFTED);
        entity.setLiftedBy(actorId);
        entity.setLiftedReason(reason.trim());
        entity.setLiftedAt(now);
        restrictionRepository.save(entity);

        if (entity.getScope() == RestrictionScope.ACCOUNT_SUSPENSION) {
            boolean otherAccountSuspension = restrictionRepository
                    .findByUserIdAndStatus(entity.getUserId(), RestrictionStatus.ACTIVE).stream()
                    .anyMatch(r -> SafetyRestrictionRules.suspendsAccount(r.getScope())
                            && SafetyRestrictionRules.effectiveStatus(r.getStatus(), r.getEndsAt(), now) == RestrictionStatus.ACTIVE);
            if (!otherAccountSuspension) {
                userAccountContract.reactivateUserAccount(entity.getUserId(), reason.trim());
            }
        }
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "restriction",
                entity.getId(),
                "safety.restriction_lifted",
                "{\"actorId\":\"" + actorId + "\"}",
                now));
        return toView(entity, now);
    }

    @Transactional(readOnly = true)
    public List<RestrictionView> listUserRestrictions(UUID userId) {
        Instant now = clock.instant();
        return restrictionRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(r -> toView(r, now))
                .toList();
    }

    private static RestrictionView toView(RestrictionEntity r, Instant now) {
        return new RestrictionView(
                r.getId(),
                r.getUserId(),
                r.getScope(),
                r.getReason(),
                r.getActorId(),
                r.getStartsAt(),
                r.getEndsAt(),
                SafetyRestrictionRules.effectiveStatus(r.getStatus(), r.getEndsAt(), now),
                r.getLiftedBy(),
                r.getLiftedReason(),
                r.getLiftedAt()
        );
    }
}
