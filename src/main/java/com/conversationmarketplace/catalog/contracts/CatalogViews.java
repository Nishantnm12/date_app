package com.conversationmarketplace.catalog.contracts;

import java.util.UUID;

/** Public immutable reference vocabulary DTOs exposed by the catalog module. */
public final class CatalogViews {
    private CatalogViews() {
    }

    public record LanguageView(UUID id, String code, String name) {
    }

    public record DialectView(UUID id, UUID languageId, String code, String name) {
    }

    public record IntentView(UUID id, String code, String name, String description) {
    }

    public record TagView(UUID id, String code, String name) {
    }

    public record ListeningStyleView(UUID id, String code, String name, String description) {
    }

    public record AvatarView(UUID id, String code, String displayLabel, String assetKey) {
    }
}
