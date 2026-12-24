package com.conversationmarketplace.catalog.contracts;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Cross-module contract for listing and validating active reference vocabulary. */
public interface CatalogContract {
    List<CatalogViews.LanguageView> listActiveLanguages();

    List<CatalogViews.DialectView> listActiveDialects(UUID languageIdOrNull);

    List<CatalogViews.IntentView> listActiveIntents();

    List<CatalogViews.TagView> listActiveTags();

    List<CatalogViews.ListeningStyleView> listActiveListeningStyles();

    List<CatalogViews.AvatarView> listActiveAvatars();

    CatalogViews.LanguageView requireActiveLanguage(UUID languageId);

    CatalogViews.DialectView requireActiveDialectForLanguage(UUID dialectId, UUID languageId);

    CatalogViews.IntentView requireActiveIntent(UUID intentId);

    CatalogViews.ListeningStyleView requireActiveStyle(UUID styleId);

    CatalogViews.AvatarView requireActiveAvatar(UUID avatarId);

    void requireAllActiveTags(Collection<UUID> tagIds);
}
