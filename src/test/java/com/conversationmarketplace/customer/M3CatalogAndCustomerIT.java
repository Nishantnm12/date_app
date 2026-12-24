package com.conversationmarketplace.customer;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.users.application.UserAccountService;
import com.conversationmarketplace.users.application.UserOnboardingService;
import com.conversationmarketplace.users.contracts.PolicyKind;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class M3CatalogAndCustomerIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountService userAccountService;
    @Autowired UserOnboardingService onboardingService;
    @Autowired AuthSessionJpaRepository sessionRepository;
    @Autowired JwtCodec jwtCodec;

    @Test
    void catalogVocabularyCustomerProfilePreferencesAndDialectConstraints() throws Exception {
        var onboardingUser = userAccountService.findOrCreateOnboardingUser("+919822222201");
        var onboardingSession = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), onboardingUser.id(), "mobile", onboardingUser.eligibilityVersion(), Instant.now()));
        String onboardingJwt = jwtCodec.issueAccessToken(
                onboardingUser.id(), onboardingSession.getId(), onboardingUser.eligibilityVersion(),
                AuthenticatedPrincipal.SCOPE_ONBOARDING, false);

        // Onboarding-only user cannot access catalog or customer preferences
        mvc.perform(get("/api/v1/catalog/languages")
                        .header("Authorization", "Bearer " + onboardingJwt))
                .andExpect(status().isForbidden());

        String customerJwt = createMarketplaceJwt(onboardingUser.id());
        UUID otherUserId = createActiveUser("+919822222202");

        // Catalog returns seeded languages, dialects, intents, tags, 4 listening styles, avatars
        String langsJson = mvc.perform(get("/api/v1/catalog/languages")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andReturn().getResponse().getContentAsString();
        JsonNode langs = objectMapper.readTree(langsJson);
        String englishId = findIdByCode(langs, "en");
        String hindiId = findIdByCode(langs, "hi");

        String dialectsJson = mvc.perform(get("/api/v1/catalog/dialects")
                        .param("languageId", hindiId)
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String hindiDialectId = findIdByCode(objectMapper.readTree(dialectsJson), "hi-IN-north");

        String intentsJson = mvc.perform(get("/api/v1/catalog/intents")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String intentId = objectMapper.readTree(intentsJson).get(0).get("id").asText();

        String stylesJson = mvc.perform(get("/api/v1/catalog/listening-styles")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andReturn().getResponse().getContentAsString();
        String styleId = findIdByCode(objectMapper.readTree(stylesJson), "LISTEN_WITHOUT_ADVICE");

        String tagsJson = mvc.perform(get("/api/v1/catalog/tags")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String tagId = objectMapper.readTree(tagsJson).get(0).get("id").asText();

        String avatarsJson = mvc.perform(get("/api/v1/catalog/avatars")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String avatarId = objectMapper.readTree(avatarsJson).get(0).get("id").asText();

        // Customer profile rejects contact info and invalid spend limits, accepts valid pseudonym + avatar + limits
        mvc.perform(put("/api/v1/me/customer-profile")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Reach +919822222201\",\"avatarId\":\"" + avatarId + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CONTACT_EXCHANGE_PROHIBITED"));

        mvc.perform(put("/api/v1/me/customer-profile")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"CalmListener\",\"avatarId\":\"" + avatarId + "\",\"dailySpendLimitPaise\":50000,\"weeklySpendLimitPaise\":20000}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("WEEKLY_LIMIT_BELOW_DAILY"));

        mvc.perform(put("/api/v1/me/customer-profile")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"QuietFox\",\"avatarId\":\"" + avatarId + "\",\"dailySpendLimitPaise\":50000,\"weeklySpendLimitPaise\":200000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("QuietFox"))
                .andExpect(jsonPath("$.dailySpendLimitPaise").value(50000));

        // Preferences reject dialect belonging to another language (English language + Hindi dialect)
        mvc.perform(put("/api/v1/me/preferences")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"intentId\":\"" + intentId + "\",\"preferredStyleId\":\"" + styleId + "\",\"languageIds\":[\"" + englishId + "\"],\"dialects\":[{\"languageId\":\"" + englishId + "\",\"dialectId\":\"" + hindiDialectId + "\"}]}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DIALECT_LANGUAGE_MISMATCH"));

        // Valid preferences save and update cleanly
        mvc.perform(put("/api/v1/me/preferences")
                        .header("Authorization", "Bearer " + customerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"intentId\":\"" + intentId + "\",\"preferredStyleId\":\"" + styleId + "\",\"languageIds\":[\"" + hindiId + "\"],\"dialects\":[{\"languageId\":\"" + hindiId + "\",\"dialectId\":\"" + hindiDialectId + "\"}],\"tagIds\":[\"" + tagId + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intentId").value(intentId))
                .andExpect(jsonPath("$.preferredStyleId").value(styleId));

        mvc.perform(get("/api/v1/me/preferences")
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dialects[0].dialectId").value(hindiDialectId));

        // Repeat listener preference rejects self and saves/deletes valid listener
        mvc.perform(put("/api/v1/me/repeat-listeners/" + onboardingUser.id())
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(put("/api/v1/me/repeat-listeners/" + otherUserId)
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listenerId").value(otherUserId.toString()));

        mvc.perform(delete("/api/v1/me/repeat-listeners/" + otherUserId)
                        .header("Authorization", "Bearer " + customerJwt))
                .andExpect(status().isNoContent());
    }

    private String findIdByCode(JsonNode array, String code) {
        for (JsonNode node : array) {
            if (code.equals(node.get("code").asText())) {
                return node.get("id").asText();
            }
        }
        throw new AssertionError("Missing code: " + code);
    }

    private UUID createActiveUser(String phone) {
        var user = userAccountService.findOrCreateOnboardingUser(phone);
        completeOnboarding(user.id());
        return user.id();
    }

    private String createMarketplaceJwt(UUID userId) {
        completeOnboarding(userId);
        var refreshed = userAccountService.findById(userId).orElseThrow();
        var session = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), userId, "mobile", refreshed.eligibilityVersion(), Instant.now()));
        return jwtCodec.issueAccessToken(
                userId, session.getId(), refreshed.eligibilityVersion(),
                AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
    }

    private void completeOnboarding(UUID userId) {
        onboardingService.attestAdult(userId, true);
        onboardingService.acceptConsents(userId, List.of(
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.TERMS, "1.0"),
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.PRIVACY, "1.0"),
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.COMMUNITY_GUIDELINES, "1.0")));
        onboardingService.completeOnboarding(userId);
    }
}
