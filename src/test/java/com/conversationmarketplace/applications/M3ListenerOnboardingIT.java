package com.conversationmarketplace.applications;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.administration.application.RbacService;
import com.conversationmarketplace.administration.contracts.RoleAuthorizationContract;
import com.conversationmarketplace.catalog.contracts.CatalogContract;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileContract;
import com.conversationmarketplace.listenerprofiles.contracts.ListenerProfileStatus;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.users.application.UserAccountService;
import com.conversationmarketplace.users.application.UserOnboardingService;
import com.conversationmarketplace.users.contracts.PolicyKind;
import com.conversationmarketplace.verification.infrastructure.LocalDevKycProviderAdapter;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class M3ListenerOnboardingIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountService userAccountService;
    @Autowired UserOnboardingService onboardingService;
    @Autowired AuthSessionJpaRepository sessionRepository;
    @Autowired JwtCodec jwtCodec;
    @Autowired CatalogContract catalogContract;
    @Autowired LocalDevKycProviderAdapter devKycAdapter;
    @Autowired RbacService rbacService;
    @Autowired RoleAuthorizationContract roleAuthorizationContract;
    @Autowired ListenerProfileContract listenerProfileContract;

    @Test
    void fullListenerPrerequisiteMatrixVoiceQuarantineUnauthorizedApprovalActivationRatesAndSuspension() throws Exception {
        String applicantPhone = "+919855555501";
        UUID applicantId = createActiveUser(applicantPhone);
        UUID moderatorId = createActiveUser("+919855555502");
        UUID rateAdminId = createActiveUser("+919855555503");
        rbacService.grantRole(null, moderatorId, "MODERATOR", "Review listener applications");
        rbacService.grantRole(null, rateAdminId, "ADMIN", "Manage listener rates");

        String applicantJwt = issueJwt(applicantId, AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
        String modNoMfaJwt = issueJwt(moderatorId, AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
        String modMfaJwt = issueJwt(moderatorId, AuthenticatedPrincipal.SCOPE_STAFF, true);
        String adminMfaJwt = issueJwt(rateAdminId, AuthenticatedPrincipal.SCOPE_STAFF, true);

        UUID langId = catalogContract.listActiveLanguages().getFirst().id();
        UUID intentId = catalogContract.listActiveIntents().getFirst().id();
        UUID styleId = catalogContract.listActiveListeningStyles().getFirst().id();
        UUID tagId = catalogContract.listActiveTags().getFirst().id();
        UUID avatarId = catalogContract.listActiveAvatars().getFirst().id();

        // 1. Under-18 declared age is rejected
        String underageBody = applicationJson(17, "YoungApplicant", "Supportive listener bio", avatarId, langId, intentId, styleId, tagId);
        mvc.perform(post("/api/v1/listener-applications")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(underageBody))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ADULT_ELIGIBILITY_REQUIRED"));

        // 2. Create valid draft application
        String validBody = applicationJson(25, "EmpatheticVoice", "Here to listen calmly without judgment.", avatarId, langId, intentId, styleId, tagId);
        String createdJson = mvc.perform(post("/api/v1/listener-applications")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        String appId = objectMapper.readTree(createdJson).get("id").asText();

        // Cannot submit before KYC, training, and voice intro
        mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/submission")
                        .header("Authorization", "Bearer " + applicantJwt))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("KYC_VERIFICATION_REQUIRED"));

        // 3. Complete KYC via hosted webhook
        String initKyc = mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/verification-requests")
                        .header("Authorization", "Bearer " + applicantJwt))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String providerRef = objectMapper.readTree(initKyc).get("providerReference").asText();
        String kycBody = "{\"providerReference\":\"" + providerRef + "\",\"status\":\"VERIFIED\",\"ageOver18\":true,\"expiresAt\":\"" + Instant.now().plusSeconds(3600) + "\"}";
        mvc.perform(post("/api/v1/webhooks/kyc/dev-kyc")
                        .header("X-Kyc-Signature", devKycAdapter.sign(kycBody))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(kycBody))
                .andExpect(status().isOk());

        // Still cannot submit before training
        mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/submission")
                        .header("Authorization", "Bearer " + applicantJwt))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TRAINING_PREREQUISITE_REQUIRED"));

        // 4. Complete training modules & pass scenario assessment
        String modulesJson = mvc.perform(get("/api/v1/me/listener-applications/" + appId + "/training-modules")
                        .header("Authorization", "Bearer " + applicantJwt))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode modules = objectMapper.readTree(modulesJson);
        assertThat(modules != null && modules.isArray())
                .as("Expected training-modules response to be a JSON array")
                .isTrue();
        assertThat(modules)
                .extracting(m -> m.path("code").asText())
                .contains("CODE_OF_CONDUCT", "SAFETY_AND_NON_CLINICAL");

        for (JsonNode m : modules) {
            String moduleId = requireTextField(m, "id", "training module");
            mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/training-completions")
                            .header("Authorization", "Bearer " + applicantJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"moduleId\":\"" + moduleId + "\"}"))
                    .andExpect(status().isCreated());
        }
        String assessmentId = extractFirstAvailableAssessmentId(modules);
        String attemptJson = mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/assessment-attempts")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assessmentId\":\"" + assessmentId + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode attempt = objectMapper.readTree(attemptJson);
        String attemptId = requireTextField(attempt, "id", "assessment attempt");
        JsonNode questions = requireArrayWithMinSize(attempt, "questions", 2, "assessment attempt");
        JsonNode q1 = questions.get(0);
        JsonNode q2 = questions.get(1);
        String q1Id = requireTextField(q1, "id", "question 1");
        String q1Right = requireTextField(requireArrayWithMinSize(q1, "options", 2, "question 1").get(1), "id", "question 1 option 2");
        String q2Id = requireTextField(q2, "id", "question 2");
        String q2Right = requireTextField(requireArrayWithMinSize(q2, "options", 1, "question 2").get(0), "id", "question 2 option 1");
        mvc.perform(post("/api/v1/me/assessment-attempts/" + attemptId + "/submission")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[{\"questionId\":\"" + q1Id + "\",\"selectedOptionId\":\"" + q1Right + "\"},{\"questionId\":\"" + q2Id + "\",\"selectedOptionId\":\"" + q2Right + "\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PASSED"));

        // Still cannot submit before clean voice intro
        mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/submission")
                        .header("Authorization", "Bearer " + applicantJwt))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VOICE_INTRO_REQUIRED"));

        // 5. Voice upload: quarantined file cannot be submitted or approved; clean file succeeds
        String authJson = mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/voice-upload-authorizations")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mime\":\"audio/mpeg\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String objectKey = objectMapper.readTree(authJson).get("objectKey").asText();

        String quarantinedJson = mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/voice-assets")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objectKey\":\"" + objectKey + "\",\"mime\":\"audio/mpeg\",\"bytes\":102400,\"durationSeconds\":20,\"checksum\":\"quarantine:abc\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scanStatus").value("QUARANTINED"))
                .andReturn().getResponse().getContentAsString();
        String quarantinedId = objectMapper.readTree(quarantinedJson).get("id").asText();

        mvc.perform(post("/api/v1/admin/listener-applications/" + appId + "/voice-assets/" + quarantinedId + "/decisions")
                        .header("Authorization", "Bearer " + modMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"reason\":\"Trying to approve quarantined\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VOICE_NOT_CLEAN"));

        // Upload clean voice asset
        String cleanAuthJson = mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/voice-upload-authorizations")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mime\":\"audio/mpeg\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String cleanKey = objectMapper.readTree(cleanAuthJson).get("objectKey").asText();
        String cleanAssetJson = mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/voice-assets")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objectKey\":\"" + cleanKey + "\",\"mime\":\"audio/mpeg\",\"bytes\":204800,\"durationSeconds\":25,\"checksum\":\"sha256:clean\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scanStatus").value("CLEAN"))
                .andReturn().getResponse().getContentAsString();
        String cleanAssetId = objectMapper.readTree(cleanAssetJson).get("id").asText();

        // 6. Submit application cleanly
        mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/submission")
                        .header("Authorization", "Bearer " + applicantJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        // 7. Unauthorized approval negatives (customer, staff without MFA) + voice-approval prerequisite
        mvc.perform(post("/api/v1/admin/listener-applications/" + appId + "/decisions")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"initialRatePaisePerMinute\":500,\"reason\":\"Self approve\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/v1/admin/listener-applications/" + appId + "/decisions")
                        .header("Authorization", "Bearer " + modNoMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"initialRatePaisePerMinute\":500,\"reason\":\"No MFA\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MFA_REQUIRED"));

        mvc.perform(post("/api/v1/admin/listener-applications/" + appId + "/decisions")
                        .header("Authorization", "Bearer " + modMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"initialRatePaisePerMinute\":500,\"reason\":\"Approve before voice review\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VOICE_APPROVAL_REQUIRED"));

        // 8. Moderator approves voice intro & approves application -> LISTENER role + active profile + initial rate
        mvc.perform(post("/api/v1/admin/listener-applications/" + appId + "/voice-assets/" + cleanAssetId + "/decisions")
                        .header("Authorization", "Bearer " + modMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"reason\":\"Clear voice intro, no contact info\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("APPROVED"));

        mvc.perform(post("/api/v1/admin/listener-applications/" + appId + "/decisions")
                        .header("Authorization", "Bearer " + modMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"initialRatePaisePerMinute\":500,\"reason\":\"All prerequisites verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        assertThat(roleAuthorizationContract.resolveRoleCodes(applicantId)).contains("CUSTOMER", "LISTENER");
        var publicProfile = listenerProfileContract.findPublicProfile(applicantId, Instant.now()).orElseThrow();
        assertThat(publicProfile.status()).isEqualTo(ListenerProfileStatus.ACTIVE);
        assertThat(publicProfile.currentRatePaisePerUnit()).isEqualTo(500L);

        // Fresh listener JWT can read/update own safe profile (no phone PII!)
        String listenerJwt = issueJwt(applicantId, AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
        String ownProfileJson = mvc.perform(get("/api/v1/me/listener-profile")
                        .header("Authorization", "Bearer " + listenerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("EmpatheticVoice"))
                .andExpect(jsonPath("$.currentRatePaisePerUnit").value(500))
                .andReturn().getResponse().getContentAsString();
        assertThat(ownProfileJson).doesNotContain(applicantPhone).doesNotContain("9855555501");

        // Self-bio update rejects contact details
        mvc.perform(patch("/api/v1/me/listener-profile")
                        .header("Authorization", "Bearer " + listenerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bio\":\"Call me on 9855555501 anytime!\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CONTACT_EXCHANGE_PROHIBITED"));

        // 9. Rate admin cannot set retroactive rate, CAN schedule future rate
        mvc.perform(post("/api/v1/admin/listeners/" + applicantId + "/rate-configurations")
                        .header("Authorization", "Bearer " + adminMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paisePerMinute\":800,\"effectiveFrom\":\"" + Instant.now().minusSeconds(60) + "\",\"policyVersion\":\"1.0\",\"reason\":\"Retroactive test\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("RETROACTIVE_RATE_FORBIDDEN"));

        mvc.perform(post("/api/v1/admin/listeners/" + applicantId + "/rate-configurations")
                        .header("Authorization", "Bearer " + adminMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paisePerMinute\":800,\"effectiveFrom\":\"" + Instant.now().plusSeconds(3600) + "\",\"policyVersion\":\"1.1\",\"reason\":\"Scheduled tier upgrade\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paisePerUnit").value(800));

        // 10. Later suspension revokes LISTENER role, updates profile to SUSPENDED, invalidates prior JWT
        mvc.perform(post("/api/v1/admin/listeners/" + applicantId + "/profile-decisions")
                        .header("Authorization", "Bearer " + modMfaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"SUSPEND\",\"reason\":\"Safety review hold\"}"))
                .andExpect(status().isNoContent());

        assertThat(roleAuthorizationContract.resolveRoleCodes(applicantId)).doesNotContain("LISTENER");
        assertThat(listenerProfileContract.findPublicProfile(applicantId, Instant.now()).orElseThrow().status())
                .isEqualTo(ListenerProfileStatus.SUSPENDED);
        mvc.perform(get("/api/v1/me/listener-profile")
                        .header("Authorization", "Bearer " + listenerJwt))
                .andExpect(status().isUnauthorized());
    }

    private static String applicationJson(
            int age, String displayName, String bio, UUID avatarId,
            UUID langId, UUID intentId, UUID styleId, UUID tagId) {
        return """
                {
                  "declaredAge": %d,
                  "displayName": "%s",
                  "bio": "%s",
                  "avatarId": "%s",
                  "availabilitySummary": "Weekdays 18:00-22:00 IST",
                  "languageIds": ["%s"],
                  "intentIds": ["%s"],
                  "styleIds": ["%s"],
                  "tagIds": ["%s"]
                }
                """.formatted(age, displayName, bio, avatarId, langId, intentId, styleId, tagId);
    }

    private UUID createActiveUser(String phone) {
        var user = userAccountService.findOrCreateOnboardingUser(phone);
        onboardingService.attestAdult(user.id(), true);
        onboardingService.acceptConsents(user.id(), List.of(
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.TERMS, "1.0"),
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.PRIVACY, "1.0"),
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.COMMUNITY_GUIDELINES, "1.0")));
        onboardingService.completeOnboarding(user.id());
        roleAuthorizationContract.assignDefaultCustomerRole(user.id());
        return user.id();
    }

    private static String extractFirstAvailableAssessmentId(JsonNode modules) {
        assertThat(modules != null && modules.isArray())
                .as("Expected training modules response to be a non-null JSON array")
                .isTrue();
        for (JsonNode module : modules) {
            if (module == null || !module.isObject()) {
                continue;
            }
            JsonNode assessments = module.get("assessments");
            if (assessments == null || !assessments.isArray() || assessments.isEmpty()) {
                continue;
            }
            JsonNode assessment = assessments.get(0);
            String assessmentId = requireTextField(assessment, "id", "assessment in module " + module.path("code").asText("unknown"));
            UUID.fromString(assessmentId);
            return assessmentId;
        }
        throw new AssertionError("No training assessment found in any returned training module: " + modules);
    }

    private static JsonNode requireArrayWithMinSize(JsonNode parent, String fieldName, int minSize, String context) {
        assertThat(parent != null && parent.isObject())
                .as("Expected JSON object for %s", context)
                .isTrue();
        JsonNode array = parent.get(fieldName);
        assertThat(array != null && array.isArray() && array.size() >= minSize)
                .as("Expected array '%s' with at least %d item(s) in %s, got: %s", fieldName, minSize, context, parent)
                .isTrue();
        return array;
    }

    private static String requireTextField(JsonNode node, String fieldName, String context) {
        assertThat(node != null && node.isObject())
                .as("Expected JSON object for %s", context)
                .isTrue();
        JsonNode value = node.get(fieldName);
        assertThat(value != null && value.isTextual() && !value.asText().isBlank())
                .as("Expected non-blank textual field '%s' in %s, got: %s", fieldName, context, node)
                .isTrue();
        return value.asText();
    }

    private String issueJwt(UUID userId, String scope, boolean mfaVerified) {
        var refreshed = userAccountService.findById(userId).orElseThrow();
        var session = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), userId, "test", refreshed.eligibilityVersion(), Instant.now()));
        return jwtCodec.issueAccessToken(userId, session.getId(), refreshed.eligibilityVersion(), scope, mfaVerified);
    }
}
