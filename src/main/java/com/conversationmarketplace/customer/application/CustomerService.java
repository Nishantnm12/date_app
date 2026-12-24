package com.conversationmarketplace.customer.application;

import com.conversationmarketplace.catalog.contracts.CatalogContract;
import com.conversationmarketplace.catalog.contracts.CatalogViews;
import com.conversationmarketplace.customer.contracts.CustomerContract;
import com.conversationmarketplace.customer.contracts.CustomerPreferenceSnapshot;
import com.conversationmarketplace.customer.domain.CustomerProfileRules;
import com.conversationmarketplace.customer.infrastructure.*;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.users.contracts.UserAccountContract;
import com.conversationmarketplace.users.contracts.UserSnapshot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CustomerService implements CustomerContract {
    private final CustomerProfileJpaRepository profileRepository;
    private final CustomerPreferenceJpaRepository preferenceRepository;
    private final CustomerLanguageJpaRepository languageRepository;
    private final CustomerDialectJpaRepository dialectRepository;
    private final CustomerTagJpaRepository tagRepository;
    private final RepeatListenerPreferenceJpaRepository repeatRepository;
    private final UserAccountContract userAccountContract;
    private final CatalogContract catalogContract;
    private final Clock clock = Clock.systemUTC();

    public CustomerService(
            CustomerProfileJpaRepository profileRepository,
            CustomerPreferenceJpaRepository preferenceRepository,
            CustomerLanguageJpaRepository languageRepository,
            CustomerDialectJpaRepository dialectRepository,
            CustomerTagJpaRepository tagRepository,
            RepeatListenerPreferenceJpaRepository repeatRepository,
            UserAccountContract userAccountContract,
            CatalogContract catalogContract) {
        this.profileRepository = profileRepository;
        this.preferenceRepository = preferenceRepository;
        this.languageRepository = languageRepository;
        this.dialectRepository = dialectRepository;
        this.tagRepository = tagRepository;
        this.repeatRepository = repeatRepository;
        this.userAccountContract = userAccountContract;
        this.catalogContract = catalogContract;
    }

    @Transactional(readOnly = true)
    public CustomerViews.CustomerProfileView getProfile(UUID userId) {
        CustomerProfileEntity entity = profileRepository.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "CUSTOMER_PROFILE_NOT_FOUND", "Customer profile not configured."));
        CatalogViews.AvatarView avatar = catalogContract.requireActiveAvatar(entity.getAvatarCatalogId());
        return toProfileView(entity, avatar.assetKey());
    }

    @Transactional
    public CustomerViews.CustomerProfileView upsertProfile(
            UUID userId,
            String displayName,
            UUID avatarId,
            Long dailySpendLimitPaise,
            Long weeklySpendLimitPaise) {
        requireEligibleUser(userId);
        String validatedName;
        try {
            validatedName = CustomerProfileRules.validatePseudonym(displayName);
            CustomerProfileRules.validateSpendLimits(dailySpendLimitPaise, weeklySpendLimitPaise);
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Customer profile settings are invalid.");
        }
        CatalogViews.AvatarView avatar = catalogContract.requireActiveAvatar(avatarId);
        Instant now = clock.instant();
        CustomerProfileEntity entity = profileRepository.findById(userId)
                .map(existing -> {
                    existing.setDisplayName(validatedName);
                    existing.setAvatarCatalogId(avatar.id());
                    existing.setDailySpendLimitPaise(dailySpendLimitPaise);
                    existing.setWeeklySpendLimitPaise(weeklySpendLimitPaise);
                    existing.setUpdatedAt(now);
                    return existing;
                })
                .orElseGet(() -> new CustomerProfileEntity(
                        userId, validatedName, avatar.id(), dailySpendLimitPaise, weeklySpendLimitPaise, now));
        CustomerProfileEntity saved = profileRepository.save(entity);
        return toProfileView(saved, avatar.assetKey());
    }

    @Transactional(readOnly = true)
    public CustomerViews.CustomerPreferencesView getPreferences(UUID userId) {
        CustomerPreferenceEntity pref = preferenceRepository.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "PREFERENCES_NOT_FOUND", "Customer preferences not configured."));
        List<UUID> languageIds = languageRepository.findByIdCustomerId(userId).stream()
                .map(l -> l.getId().languageId())
                .toList();
        List<CustomerViews.DialectSelection> dialects = dialectRepository.findByIdCustomerId(userId).stream()
                .map(d -> new CustomerViews.DialectSelection(d.getLanguageId(), d.getId().dialectId()))
                .toList();
        List<UUID> tagIds = tagRepository.findByIdCustomerId(userId).stream()
                .map(t -> t.getId().tagId())
                .toList();
        return new CustomerViews.CustomerPreferencesView(
                userId, pref.getIntentId(), pref.getPreferredStyleId(), languageIds, dialects, tagIds, pref.getUpdatedAt());
    }

    @Transactional
    public CustomerViews.CustomerPreferencesView upsertPreferences(
            UUID userId,
            UUID intentId,
            UUID preferredStyleId,
            Collection<UUID> languageIds,
            Collection<CustomerViews.DialectSelection> dialects,
            Collection<UUID> tagIds) {
        requireEligibleUser(userId);
        if (languageIds == null || languageIds.isEmpty()) {
            throw new ApiProblemException(422, "LANGUAGE_REQUIRED", "At least one preferred language is required.");
        }
        catalogContract.requireActiveIntent(intentId);
        catalogContract.requireActiveStyle(preferredStyleId);
        Set<UUID> uniqueLangs = new LinkedHashSet<>(languageIds);
        for (UUID langId : uniqueLangs) {
            catalogContract.requireActiveLanguage(langId);
        }
        List<CustomerViews.DialectSelection> uniqueDialects = dialects == null ? List.of() : dialects.stream().distinct().toList();
        for (CustomerViews.DialectSelection selection : uniqueDialects) {
            if (!uniqueLangs.contains(selection.languageId())) {
                throw new ApiProblemException(422, "DIALECT_LANGUAGE_NOT_SELECTED", "Dialect language must be in preferred languages.");
            }
            catalogContract.requireActiveDialectForLanguage(selection.dialectId(), selection.languageId());
        }
        Set<UUID> uniqueTags = tagIds == null ? Set.of() : new LinkedHashSet<>(tagIds);
        catalogContract.requireAllActiveTags(uniqueTags);

        Instant now = clock.instant();
        CustomerPreferenceEntity pref = preferenceRepository.findById(userId)
                .map(existing -> {
                    existing.setIntentId(intentId);
                    existing.setPreferredStyleId(preferredStyleId);
                    existing.setUpdatedAt(now);
                    return existing;
                })
                .orElseGet(() -> new CustomerPreferenceEntity(userId, intentId, preferredStyleId, now));
        preferenceRepository.save(pref);

        dialectRepository.deleteByIdCustomerId(userId);
        dialectRepository.flush();
        languageRepository.deleteByIdCustomerId(userId);
        languageRepository.flush();
        tagRepository.deleteByIdCustomerId(userId);
        tagRepository.flush();

        for (UUID langId : uniqueLangs) {
            languageRepository.save(new CustomerLanguageEntity(userId, langId));
        }
        languageRepository.flush();
        for (CustomerViews.DialectSelection selection : uniqueDialects) {
            dialectRepository.save(new CustomerDialectEntity(userId, selection.languageId(), selection.dialectId()));
        }
        for (UUID tagId : uniqueTags) {
            tagRepository.save(new CustomerTagEntity(userId, tagId));
        }

        return new CustomerViews.CustomerPreferencesView(
                userId, intentId, preferredStyleId, List.copyOf(uniqueLangs), uniqueDialects, List.copyOf(uniqueTags), now);
    }

    @Transactional
    public CustomerViews.RepeatListenerView addRepeatListener(UUID customerId, UUID listenerId) {
        requireEligibleUser(customerId);
        try {
            CustomerProfileRules.validateRepeatListener(customerId, listenerId);
        } catch (IllegalArgumentException ex) {
            throw new ApiProblemException(422, ex.getMessage(), "Cannot favourite yourself as a repeat listener.");
        }
        userAccountContract.findById(listenerId)
                .orElseThrow(() -> new ApiProblemException(404, "LISTENER_NOT_FOUND", "Target listener not found."));
        var key = new RepeatListenerPreferenceEntity.RepeatListenerId(customerId, listenerId);
        RepeatListenerPreferenceEntity entity = repeatRepository.findById(key)
                .orElseGet(() -> repeatRepository.save(new RepeatListenerPreferenceEntity(customerId, listenerId, clock.instant())));
        return new CustomerViews.RepeatListenerView(listenerId, entity.getCreatedAt());
    }

    @Transactional
    public void removeRepeatListener(UUID customerId, UUID listenerId) {
        repeatRepository.deleteById(new RepeatListenerPreferenceEntity.RepeatListenerId(customerId, listenerId));
    }

    @Transactional(readOnly = true)
    public List<CustomerViews.RepeatListenerView> listRepeatListeners(UUID customerId) {
        return repeatRepository.findByIdCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(r -> new CustomerViews.RepeatListenerView(r.getId().listenerId(), r.getCreatedAt()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerPreferenceSnapshot> findPreferences(UUID customerId) {
        Optional<CustomerPreferenceEntity> prefOpt = preferenceRepository.findById(customerId);
        if (prefOpt.isEmpty()) {
            return Optional.empty();
        }
        CustomerPreferenceEntity pref = prefOpt.get();
        Set<UUID> languageIds = languageRepository.findByIdCustomerId(customerId).stream()
                .map(l -> l.getId().languageId())
                .collect(Collectors.toUnmodifiableSet());
        Map<UUID, Set<UUID>> dialectsByLang = dialectRepository.findByIdCustomerId(customerId).stream()
                .collect(Collectors.groupingBy(
                        CustomerDialectEntity::getLanguageId,
                        Collectors.mapping(d -> d.getId().dialectId(), Collectors.toUnmodifiableSet())));
        Set<UUID> tagIds = tagRepository.findByIdCustomerId(customerId).stream()
                .map(t -> t.getId().tagId())
                .collect(Collectors.toUnmodifiableSet());
        Optional<CustomerProfileEntity> profileOpt = profileRepository.findById(customerId);
        return Optional.of(new CustomerPreferenceSnapshot(
                customerId,
                pref.getIntentId(),
                pref.getPreferredStyleId(),
                languageIds,
                dialectsByLang,
                tagIds,
                profileOpt.map(CustomerProfileEntity::getDailySpendLimitPaise).orElse(null),
                profileOpt.map(CustomerProfileEntity::getWeeklySpendLimitPaise).orElse(null)
        ));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasCompletePreferences(UUID customerId) {
        return findPreferences(customerId)
                .map(p -> p.intentId() != null && p.preferredStyleId() != null && !p.languageIds().isEmpty())
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> findRepeatListenerIds(UUID customerId) {
        return repeatRepository.findByIdCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(r -> r.getId().listenerId())
                .collect(Collectors.toUnmodifiableSet());
    }

    private void requireEligibleUser(UUID userId) {
        UserSnapshot user = userAccountContract.findById(userId)
                .orElseThrow(() -> new ApiProblemException(404, "USER_NOT_FOUND", "User account not found."));
        if (!user.isMarketplaceEligible()) {
            throw new ApiProblemException(403, "ACCOUNT_UNAVAILABLE", "Account must be active to configure customer preferences.");
        }
    }

    private static CustomerViews.CustomerProfileView toProfileView(CustomerProfileEntity entity, String assetKey) {
        return new CustomerViews.CustomerProfileView(
                entity.getUserId(),
                entity.getDisplayName(),
                entity.getAvatarCatalogId(),
                assetKey,
                entity.getDailySpendLimitPaise(),
                entity.getWeeklySpendLimitPaise(),
                entity.getUpdatedAt()
        );
    }
}
