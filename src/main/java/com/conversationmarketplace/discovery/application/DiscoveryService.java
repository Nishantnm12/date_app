package com.conversationmarketplace.discovery.application;

import com.conversationmarketplace.customer.contracts.CustomerContract;
import com.conversationmarketplace.customer.contracts.CustomerPreferenceSnapshot;
import com.conversationmarketplace.discovery.contracts.DiscoveryContract;
import com.conversationmarketplace.discovery.contracts.PublicListenerCard;
import com.conversationmarketplace.discovery.domain.DiscoveryRankingRules;
import com.conversationmarketplace.discovery.infrastructure.MatchAttemptEntity;
import com.conversationmarketplace.discovery.infrastructure.MatchAttemptJpaRepository;
import com.conversationmarketplace.discovery.infrastructure.RankingConfigurationEntity;
import com.conversationmarketplace.discovery.infrastructure.RankingConfigurationJpaRepository;
import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileContract;
import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileSnapshot;
import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileStatus;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.EventOutbox;
import com.conversationmarketplace.platform.contracts.OutboxEvent;
import com.conversationmarketplace.platform.contracts.SensitiveDataProtector;
import com.conversationmarketplace.presence.contracts.PresenceContract;
import com.conversationmarketplace.reporting.contracts.ReportingContract;
import com.conversationmarketplace.safety.contracts.SafetyContract;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DiscoveryService implements DiscoveryContract {
    private static final Duration MATCH_RESERVATION_HOLD = Duration.ofSeconds(45);

    private final ListenerProfileContract listenerProfileContract;
    private final CustomerContract customerContract;
    private final PresenceContract presenceContract;
    private final ReportingContract reportingContract;
    private final SafetyContract safetyContract;
    private final UserAccountContract userAccountContract;
    private final RankingConfigurationJpaRepository rankingRepository;
    private final MatchAttemptJpaRepository matchAttemptRepository;
    private final SensitiveDataProtector dataProtector;
    private final EventOutbox outbox;
    private final Clock clock = Clock.systemUTC();

    public DiscoveryService(
            ListenerProfileContract listenerProfileContract,
            CustomerContract customerContract,
            PresenceContract presenceContract,
            ReportingContract reportingContract,
            SafetyContract safetyContract,
            UserAccountContract userAccountContract,
            RankingConfigurationJpaRepository rankingRepository,
            MatchAttemptJpaRepository matchAttemptRepository,
            SensitiveDataProtector dataProtector,
            EventOutbox outbox) {
        this.listenerProfileContract = listenerProfileContract;
        this.customerContract = customerContract;
        this.presenceContract = presenceContract;
        this.reportingContract = reportingContract;
        this.safetyContract = safetyContract;
        this.userAccountContract = userAccountContract;
        this.rankingRepository = rankingRepository;
        this.matchAttemptRepository = matchAttemptRepository;
        this.dataProtector = dataProtector;
        this.outbox = outbox;
    }

    @Transactional(readOnly = true)
    public List<PublicListenerCard> discoverListeners(
            UUID customerId,
            UUID intentIdOverride,
            UUID languageIdOverride,
            UUID styleIdOverride) {
        requireActiveCustomer(customerId);
        Instant now = clock.instant();
        SearchCriteria criteria = resolveCriteria(customerId, intentIdOverride, languageIdOverride, styleIdOverride);
        RankingConfigurationEntity config = activeRankingConfig();
        return findRankedCandidates(customerId, criteria, config, now);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PublicListenerCard> findEligibleListener(UUID customerId, UUID listenerId, Instant at) {
        if (customerId.equals(listenerId)) {
            return Optional.empty();
        }
        Optional<UserSnapshot> customer = userAccountContract.findById(customerId);
        if (customer.isEmpty() || !customer.get().isMarketplaceEligible()) {
            return Optional.empty();
        }
        if (reportingContract.isBlockedBetween(customerId, listenerId)) {
            return Optional.empty();
        }
        if (safetyContract.isRestrictedFromCalling(listenerId, at)) {
            return Optional.empty();
        }
        if (!presenceContract.isOnlineAndEligible(listenerId, at)) {
            return Optional.empty();
        }
        Optional<ListenerProfileSnapshot> profileOpt = listenerProfileContract.findPublicProfile(listenerId, at);
        if (profileOpt.isEmpty() || profileOpt.get().status() != ListenerProfileStatus.ACTIVE) {
            return Optional.empty();
        }
        return Optional.of(toCard(profileOpt.get(), true, 1.0));
    }

    @Transactional(readOnly = true)
    public PublicListenerCard getListenerCard(UUID customerId, UUID listenerId) {
        requireActiveCustomer(customerId);
        return findEligibleListener(customerId, listenerId, clock.instant())
                .orElseThrow(() -> new ApiProblemException(404, "LISTENER_UNAVAILABLE", "Listener is not available."));
    }

    @Transactional
    public DiscoveryViews.InstantMatchView instantMatch(
            UUID customerId,
            String idempotencyKey,
            UUID intentIdOverride,
            UUID languageIdOverride,
            UUID styleIdOverride) {
        requireActiveCustomer(customerId);
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ApiProblemException(400, "IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key header is required.");
        }
        String trimmedKey = idempotencyKey.trim();
        SearchCriteria criteria = resolveCriteria(customerId, intentIdOverride, languageIdOverride, styleIdOverride);
        String requestDigest = dataProtector.hashSecret(
                customerId + "|" + criteria.intentId() + "|" + criteria.languageIds() + "|" + criteria.styleId());

        Optional<MatchAttemptEntity> existingOpt = matchAttemptRepository
                .findByCustomerIdAndIdempotencyKey(customerId, trimmedKey);
        if (existingOpt.isPresent()) {
            MatchAttemptEntity existing = existingOpt.get();
            if (!existing.getRequestDigest().equals(requestDigest)) {
                throw new ApiProblemException(409, "IDEMPOTENCY_CONFLICT", "Idempotency key reused with a different payload.");
            }
            PublicListenerCard card = existing.getMatchedListenerId() == null
                    ? null
                    : listenerProfileContract.findPublicProfile(existing.getMatchedListenerId(), existing.getCreatedAt())
                    .map(p -> toCard(p, true, 1.0))
                    .orElse(null);
            return new DiscoveryViews.InstantMatchView(
                    existing.getId(), existing.getStatus(), existing.getReservedSessionId(), card,
                    existing.getRatePaisePerUnit(), existing.getRateUnitMs(),
                    existing.getRatePaisePerUnit() == null ? null : "INR",
                    existing.getRatePolicyVersion(), existing.getRankingVersion(), existing.getCreatedAt());
        }

        Instant now = clock.instant();
        RankingConfigurationEntity config = activeRankingConfig();
        List<PublicListenerCard> ranked = findRankedCandidates(customerId, criteria, config, now);

        PublicListenerCard matched = null;
        UUID reservedSessionId = null;
        for (PublicListenerCard candidate : ranked) {
            UUID candidateSessionId = UUID.randomUUID();
            if (presenceContract.tryReserveForMatch(candidate.listenerId(), candidateSessionId, MATCH_RESERVATION_HOLD, now)) {
                matched = candidate;
                reservedSessionId = candidateSessionId;
                break;
            }
        }

        String status = matched != null ? MatchAttemptEntity.STATUS_MATCHED : MatchAttemptEntity.STATUS_UNAVAILABLE;
        MatchAttemptEntity saved = matchAttemptRepository.save(new MatchAttemptEntity(
                UUID.randomUUID(),
                customerId,
                trimmedKey,
                requestDigest,
                status,
                matched == null ? null : matched.listenerId(),
                reservedSessionId,
                matched == null ? null : matched.ratePaisePerUnit(),
                matched == null ? null : matched.rateUnitMs(),
                matched == null ? null : matched.ratePolicyVersion(),
                config.getVersion(),
                now));

        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "match_attempt",
                saved.getId(),
                matched != null ? "discovery.match_found" : "discovery.match_unavailable",
                "{\"status\":\"" + status + "\",\"rankingVersion\":\"" + config.getVersion() + "\"}",
                now));

        return new DiscoveryViews.InstantMatchView(
                saved.getId(),
                saved.getStatus(),
                saved.getReservedSessionId(),
                matched,
                saved.getRatePaisePerUnit(),
                saved.getRateUnitMs(),
                saved.getRatePaisePerUnit() == null ? null : "INR",
                saved.getRatePolicyVersion(),
                saved.getRankingVersion(),
                saved.getCreatedAt());
    }

    @Transactional
    public DiscoveryViews.RankingConfigView publishRankingConfig(
            UUID actorId,
            String version,
            BigDecimal intentWeight,
            BigDecimal languageWeight,
            BigDecimal styleWeight,
            BigDecimal availabilityWeight,
            BigDecimal reliabilityWeight,
            BigDecimal qualityWeight,
            BigDecimal repeatWeight,
            String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ApiProblemException(400, "REASON_REQUIRED", "Ranking configuration reason is required.");
        }
        if (rankingRepository.findByVersion(version).isPresent()) {
            throw new ApiProblemException(409, "RANKING_VERSION_EXISTS", "Ranking configuration version already exists.");
        }
        try {
            new DiscoveryRankingRules.RankingWeights(
                    intentWeight.doubleValue(), languageWeight.doubleValue(), styleWeight.doubleValue(),
                    availabilityWeight.doubleValue(), reliabilityWeight.doubleValue(),
                    qualityWeight.doubleValue(), repeatWeight.doubleValue());
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Invalid ranking configuration weights.");
        }
        for (RankingConfigurationEntity current : rankingRepository.findByActiveTrue()) {
            current.setActive(false);
            rankingRepository.save(current);
        }
        Instant now = clock.instant();
        RankingConfigurationEntity saved = rankingRepository.save(new RankingConfigurationEntity(
                UUID.randomUUID(),
                version.trim(),
                intentWeight,
                languageWeight,
                styleWeight,
                availabilityWeight,
                reliabilityWeight,
                qualityWeight,
                repeatWeight,
                true,
                actorId,
                reason.trim(),
                now,
                now));
        outbox.append(new OutboxEvent(
                UUID.randomUUID(),
                "ranking_configuration",
                saved.getId(),
                "discovery.ranking_configured",
                "{\"version\":\"" + saved.getVersion() + "\"}",
                now));
        return new DiscoveryViews.RankingConfigView(
                saved.getId(), saved.getVersion(), saved.getIntentWeight(), saved.getLanguageWeight(),
                saved.getStyleWeight(), saved.getAvailabilityWeight(), saved.getReliabilityWeight(),
                saved.getQualityWeight(), saved.getRepeatWeight(), saved.isActive(), now);
    }

    private List<PublicListenerCard> findRankedCandidates(
            UUID customerId,
            SearchCriteria criteria,
            RankingConfigurationEntity config,
            Instant now) {
        List<ListenerProfileSnapshot> activeProfiles = listenerProfileContract.listActiveProfiles(now);
        if (activeProfiles.isEmpty()) {
            return List.of();
        }
        Set<UUID> candidateIds = activeProfiles.stream()
                .map(ListenerProfileSnapshot::listenerId)
                .collect(Collectors.toSet());
        Set<UUID> blockedIds = reportingContract.findBlockedPartnerIds(customerId);
        Set<UUID> onlineIds = presenceContract.filterOnlineAndEligible(candidateIds, now);
        Set<UUID> restrictedIds = safetyContract.findRestrictedUserIds(candidateIds, now);
        Set<UUID> repeatIds = customerContract.findRepeatListenerIds(customerId);

        DiscoveryRankingRules.RankingWeights weights = new DiscoveryRankingRules.RankingWeights(
                config.getIntentWeight().doubleValue(),
                config.getLanguageWeight().doubleValue(),
                config.getStyleWeight().doubleValue(),
                config.getAvailabilityWeight().doubleValue(),
                config.getReliabilityWeight().doubleValue(),
                config.getQualityWeight().doubleValue(),
                config.getRepeatWeight().doubleValue());

        List<PublicListenerCard> cards = new ArrayList<>();
        for (ListenerProfileSnapshot p : activeProfiles) {
            UUID lid = p.listenerId();
            boolean online = onlineIds.contains(lid);
            boolean blocked = blockedIds.contains(lid);
            boolean restricted = restrictedIds.contains(lid);
            if (!DiscoveryRankingRules.passesHardEligibility(
                    customerId, lid, p.status() == ListenerProfileStatus.ACTIVE,
                    online, blocked, restricted,
                    criteria.intentId(), criteria.languageIds(), p.intentIds(), p.languageIds())) {
                continue;
            }
            double score = DiscoveryRankingRules.scoreCandidate(
                    weights,
                    criteria.intentId(),
                    criteria.styleId(),
                    criteria.languageIds(),
                    criteria.dialectsByLang(),
                    p.intentIds(),
                    p.styleIds(),
                    p.languageIds(),
                    p.dialectIdsByLanguage(),
                    online,
                    p.reliabilityProjection(),
                    p.qualityProjection(),
                    repeatIds.contains(lid));
            cards.add(toCard(p, online, score));
        }
        cards.sort(Comparator.comparingDouble(PublicListenerCard::matchScore).reversed()
                .thenComparing(PublicListenerCard::listenerId));
        return cards;
    }

    private SearchCriteria resolveCriteria(
            UUID customerId,
            UUID intentIdOverride,
            UUID languageIdOverride,
            UUID styleIdOverride) {
        Optional<CustomerPreferenceSnapshot> prefOpt = customerContract.findPreferences(customerId);
        UUID intentId = intentIdOverride != null
                ? intentIdOverride
                : prefOpt.map(CustomerPreferenceSnapshot::intentId).orElse(null);
        if (intentId == null) {
            throw new ApiProblemException(422, "INTENT_REQUIRED", "Select a conversation intent before matching.");
        }
        Set<UUID> languageIds = languageIdOverride != null
                ? Set.of(languageIdOverride)
                : prefOpt.map(CustomerPreferenceSnapshot::languageIds).orElse(Set.of());
        if (languageIds.isEmpty()) {
            throw new ApiProblemException(422, "LANGUAGE_REQUIRED", "Select at least one language before matching.");
        }
        UUID styleId = styleIdOverride != null
                ? styleIdOverride
                : prefOpt.map(CustomerPreferenceSnapshot::preferredStyleId).orElse(null);
        Map<UUID, Set<UUID>> dialectsByLang = prefOpt.map(CustomerPreferenceSnapshot::dialectIdsByLanguage)
                .orElse(Map.of());
        return new SearchCriteria(intentId, languageIds, dialectsByLang, styleId);
    }

    private RankingConfigurationEntity activeRankingConfig() {
        return rankingRepository.findTopByActiveTrueOrderByEffectiveAtDesc()
                .orElseThrow(() -> new IllegalStateException("No active ranking configuration"));
    }

    private void requireActiveCustomer(UUID customerId) {
        UserSnapshot user = userAccountContract.findById(customerId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (!user.isMarketplaceEligible()) {
            throw new ApiProblemException(403, "ACCOUNT_UNAVAILABLE", "Account must be active.");
        }
    }

    private static PublicListenerCard toCard(ListenerProfileSnapshot p, boolean online, double score) {
        return new PublicListenerCard(
                p.listenerId(),
                p.displayName(),
                p.bio(),
                p.avatarId(),
                p.avatarAssetKey(),
                p.languageIds(),
                p.dialectIdsByLanguage(),
                p.intentIds(),
                p.styleIds(),
                p.tagIds(),
                p.approvedVoiceObjectKey(),
                p.currentRatePaisePerUnit(),
                p.currentRateUnitMs(),
                p.currency(),
                p.ratePolicyVersion(),
                p.kycVerified(),
                p.trainingPassed(),
                online,
                p.qualityProjection(),
                p.reliabilityProjection(),
                score
        );
    }

    private record SearchCriteria(
            UUID intentId,
            Set<UUID> languageIds,
            Map<UUID, Set<UUID>> dialectsByLang,
            UUID styleId
    ) {
    }
}
