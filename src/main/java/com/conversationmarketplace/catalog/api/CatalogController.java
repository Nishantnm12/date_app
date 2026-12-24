package com.conversationmarketplace.catalog.api;

import com.conversationmarketplace.catalog.application.CatalogService;
import com.conversationmarketplace.catalog.contracts.CatalogViews;
import com.conversationmarketplace.platform.contracts.ApiProblemException;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.platform.contracts.SecurityPrincipalAccessor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/catalog")
public class CatalogController {
    private final CatalogService catalogService;
    private final SecurityPrincipalAccessor principalAccessor;

    public CatalogController(CatalogService catalogService, SecurityPrincipalAccessor principalAccessor) {
        this.catalogService = catalogService;
        this.principalAccessor = principalAccessor;
    }

    @GetMapping("/languages")
    public List<CatalogViews.LanguageView> languages() {
        requireEligibleUser();
        return catalogService.listActiveLanguages();
    }

    @GetMapping("/dialects")
    public List<CatalogViews.DialectView> dialects(@RequestParam(required = false) UUID languageId) {
        requireEligibleUser();
        return catalogService.listActiveDialects(languageId);
    }

    @GetMapping("/intents")
    public List<CatalogViews.IntentView> intents() {
        requireEligibleUser();
        return catalogService.listActiveIntents();
    }

    @GetMapping("/tags")
    public List<CatalogViews.TagView> tags() {
        requireEligibleUser();
        return catalogService.listActiveTags();
    }

    @GetMapping("/listening-styles")
    public List<CatalogViews.ListeningStyleView> listeningStyles() {
        requireEligibleUser();
        return catalogService.listActiveListeningStyles();
    }

    @GetMapping("/avatars")
    public List<CatalogViews.AvatarView> avatars() {
        requireEligibleUser();
        return catalogService.listActiveAvatars();
    }

    private void requireEligibleUser() {
        AuthenticatedPrincipal principal = principalAccessor.requirePrincipal();
        if (AuthenticatedPrincipal.SCOPE_ONBOARDING.equals(principal.scope())) {
            throw new ApiProblemException(403, "ONBOARDING_INCOMPLETE", "Marketplace eligibility is required.");
        }
    }
}
