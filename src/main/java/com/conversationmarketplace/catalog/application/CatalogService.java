package com.conversationmarketplace.catalog.application;

import com.conversationmarketplace.catalog.contracts.CatalogContract;
import com.conversationmarketplace.catalog.contracts.CatalogViews;
import com.conversationmarketplace.catalog.infrastructure.*;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class CatalogService implements CatalogContract {
    private final LanguageJpaRepository languageRepository;
    private final DialectJpaRepository dialectRepository;
    private final ConversationIntentJpaRepository intentRepository;
    private final ConversationTagJpaRepository tagRepository;
    private final ListeningStyleJpaRepository styleRepository;
    private final AvatarCatalogJpaRepository avatarRepository;

    public CatalogService(
            LanguageJpaRepository languageRepository,
            DialectJpaRepository dialectRepository,
            ConversationIntentJpaRepository intentRepository,
            ConversationTagJpaRepository tagRepository,
            ListeningStyleJpaRepository styleRepository,
            AvatarCatalogJpaRepository avatarRepository) {
        this.languageRepository = languageRepository;
        this.dialectRepository = dialectRepository;
        this.intentRepository = intentRepository;
        this.tagRepository = tagRepository;
        this.styleRepository = styleRepository;
        this.avatarRepository = avatarRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CatalogViews.LanguageView> listActiveLanguages() {
        return languageRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(l -> new CatalogViews.LanguageView(l.getId(), l.getCode(), l.getName()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CatalogViews.DialectView> listActiveDialects(UUID languageIdOrNull) {
        var list = languageIdOrNull == null
                ? dialectRepository.findByActiveTrueOrderByCodeAsc()
                : dialectRepository.findByLanguageIdAndActiveTrueOrderByCodeAsc(languageIdOrNull);
        return list.stream()
                .map(d -> new CatalogViews.DialectView(d.getId(), d.getLanguageId(), d.getCode(), d.getName()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CatalogViews.IntentView> listActiveIntents() {
        return intentRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(i -> new CatalogViews.IntentView(i.getId(), i.getCode(), i.getName(), i.getDescription()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CatalogViews.TagView> listActiveTags() {
        return tagRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(t -> new CatalogViews.TagView(t.getId(), t.getCode(), t.getName()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CatalogViews.ListeningStyleView> listActiveListeningStyles() {
        return styleRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(s -> new CatalogViews.ListeningStyleView(s.getId(), s.getCode(), s.getName(), s.getDescription()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CatalogViews.AvatarView> listActiveAvatars() {
        return avatarRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(a -> new CatalogViews.AvatarView(a.getId(), a.getCode(), a.getDisplayLabel(), a.getAssetKey()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogViews.LanguageView requireActiveLanguage(UUID languageId) {
        LanguageEntity entity = languageRepository.findById(languageId)
                .filter(LanguageEntity::isActive)
                .orElseThrow(() -> new ApiProblemException(422, "INVALID_LANGUAGE", "Selected language is not supported."));
        return new CatalogViews.LanguageView(entity.getId(), entity.getCode(), entity.getName());
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogViews.DialectView requireActiveDialectForLanguage(UUID dialectId, UUID languageId) {
        DialectEntity entity = dialectRepository.findById(dialectId)
                .filter(DialectEntity::isActive)
                .orElseThrow(() -> new ApiProblemException(422, "INVALID_DIALECT", "Selected dialect is not supported."));
        if (!entity.getLanguageId().equals(languageId)) {
            throw new ApiProblemException(422, "DIALECT_LANGUAGE_MISMATCH", "Dialect does not belong to the selected language.");
        }
        return new CatalogViews.DialectView(entity.getId(), entity.getLanguageId(), entity.getCode(), entity.getName());
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogViews.IntentView requireActiveIntent(UUID intentId) {
        ConversationIntentEntity entity = intentRepository.findById(intentId)
                .filter(ConversationIntentEntity::isActive)
                .orElseThrow(() -> new ApiProblemException(422, "INVALID_INTENT", "Selected conversation intent is not supported."));
        return new CatalogViews.IntentView(entity.getId(), entity.getCode(), entity.getName(), entity.getDescription());
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogViews.ListeningStyleView requireActiveStyle(UUID styleId) {
        ListeningStyleEntity entity = styleRepository.findById(styleId)
                .filter(ListeningStyleEntity::isActive)
                .orElseThrow(() -> new ApiProblemException(422, "INVALID_LISTENING_STYLE", "Selected listening style is not supported."));
        return new CatalogViews.ListeningStyleView(entity.getId(), entity.getCode(), entity.getName(), entity.getDescription());
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogViews.AvatarView requireActiveAvatar(UUID avatarId) {
        AvatarCatalogEntity entity = avatarRepository.findById(avatarId)
                .filter(AvatarCatalogEntity::isActive)
                .orElseThrow(() -> new ApiProblemException(422, "INVALID_AVATAR", "Selected avatar is not available."));
        return new CatalogViews.AvatarView(entity.getId(), entity.getCode(), entity.getDisplayLabel(), entity.getAssetKey());
    }

    @Override
    @Transactional(readOnly = true)
    public void requireAllActiveTags(Collection<UUID> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        Set<UUID> uniqueIds = Set.copyOf(tagIds);
        List<ConversationTagEntity> found = tagRepository.findAllById(uniqueIds);
        long activeCount = found.stream().filter(ConversationTagEntity::isActive).count();
        if (activeCount != uniqueIds.size()) {
            throw new ApiProblemException(422, "INVALID_TAG", "One or more selected conversation tags are not supported.");
        }
    }
}
