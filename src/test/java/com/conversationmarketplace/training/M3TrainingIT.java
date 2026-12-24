package com.conversationmarketplace.training;

import com.conversationmarketplace.IntegrationTestSupport;
import com.conversationmarketplace.administration.application.RbacService;
import com.conversationmarketplace.applications.application.ListenerApplicationService;
import com.conversationmarketplace.catalog.contracts.CatalogContract;
import com.conversationmarketplace.identity.infrastructure.AuthSessionEntity;
import com.conversationmarketplace.identity.infrastructure.AuthSessionJpaRepository;
import com.conversationmarketplace.identity.infrastructure.JwtCodec;
import com.conversationmarketplace.platform.contracts.AuthenticatedPrincipal;
import com.conversationmarketplace.training.contracts.TrainingContract;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class M3TrainingIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountService userAccountService;
    @Autowired UserOnboardingService onboardingService;
    @Autowired AuthSessionJpaRepository sessionRepository;
    @Autowired JwtCodec jwtCodec;
    @Autowired TrainingContract trainingContract;
    @Autowired RbacService rbacService;
    @Autowired ListenerApplicationService applicationService;
    @Autowired CatalogContract catalogContract;

    @Test
    void trainingCompletionScenarioScoringRetakesAndNoAnswerKeyExposure() throws Exception {
        UUID applicantId = createActiveUser("+919844444401");
        UUID adminId = createActiveUser("+919844444402");
        rbacService.grantRole(null, adminId, "ADMIN", "Training administration");

        String applicantJwt = issueJwt(applicantId, AuthenticatedPrincipal.SCOPE_MARKETPLACE, false);
        String adminJwt = issueJwt(adminId, AuthenticatedPrincipal.SCOPE_STAFF, true);
        UUID appId = createDraftApplication(applicantId);

        // Fetch required training modules & verify no answer keys ("correct") leak in response
        String modulesJson = mvc.perform(get("/api/v1/me/listener-applications/" + appId + "/training-modules")
                        .header("Authorization", "Bearer " + applicantJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andReturn().getResponse().getContentAsString();
        assertThat(modulesJson).doesNotContain("isCorrect").doesNotContain("correct");

        JsonNode modules = objectMapper.readTree(modulesJson);
        String conductModuleId = modules.get(0).get("id").asText();
        String safetyModuleId = modules.get(1).get("id").asText();
        String assessmentId = modules.get(1).get("assessments").get(0).get("id").asText();

        // Cannot start assessment before completing its module
        mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/assessment-attempts")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assessmentId\":\"" + assessmentId + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TRAINING_MODULE_NOT_COMPLETED"));

        // Complete both required modules
        mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/training-completions")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleId\":\"" + conductModuleId + "\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/training-completions")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleId\":\"" + safetyModuleId + "\"}"))
                .andExpect(status().isCreated());

        // Attempt 1: fail with wrong answer -> score 50%, status FAILED
        String attempt1Json = mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/assessment-attempts")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assessmentId\":\"" + assessmentId + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        assertThat(attempt1Json).doesNotContain("correct");

        JsonNode attempt1 = objectMapper.readTree(attempt1Json);
        String attempt1Id = attempt1.get("id").asText();
        String q1Id = attempt1.get("questions").get(0).get("id").asText();
        String q1WrongOpt = attempt1.get("questions").get(0).get("options").get(0).get("id").asText();
        String q1RightOpt = attempt1.get("questions").get(0).get("options").get(1).get("id").asText();
        String q2Id = attempt1.get("questions").get(1).get("id").asText();
        String q2RightOpt = attempt1.get("questions").get(1).get("options").get(0).get("id").asText();

        // Cross-question option injection rejected
        mvc.perform(post("/api/v1/me/assessment-attempts/" + attempt1Id + "/submission")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[{\"questionId\":\"" + q1Id + "\",\"selectedOptionId\":\"" + q2RightOpt + "\"},{\"questionId\":\"" + q2Id + "\",\"selectedOptionId\":\"" + q2RightOpt + "\"}]}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_OPTION_FOR_QUESTION"));

        mvc.perform(post("/api/v1/me/assessment-attempts/" + attempt1Id + "/submission")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[{\"questionId\":\"" + q1Id + "\",\"selectedOptionId\":\"" + q1WrongOpt + "\"},{\"questionId\":\"" + q2Id + "\",\"selectedOptionId\":\"" + q2RightOpt + "\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.scorePercent").value(50));

        assertThat(trainingContract.hasCompletedAllRequiredTrainingAndAssessments(appId)).isFalse();

        // Attempt 2 (retake): pass with 100% -> training prerequisite satisfied!
        String attempt2Id = objectMapper.readTree(
                mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/assessment-attempts")
                                .header("Authorization", "Bearer " + applicantJwt)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"assessmentId\":\"" + assessmentId + "\"}"))
                        .andExpect(status().isCreated())
                        .andReturn().getResponse().getContentAsString()).get("id").asText();

        mvc.perform(post("/api/v1/me/assessment-attempts/" + attempt2Id + "/submission")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"answers\":[{\"questionId\":\"" + q1Id + "\",\"selectedOptionId\":\"" + q1RightOpt + "\"},{\"questionId\":\"" + q2Id + "\",\"selectedOptionId\":\"" + q2RightOpt + "\"}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PASSED"))
                .andExpect(jsonPath("$.scorePercent").value(100));

        assertThat(trainingContract.hasCompletedAllRequiredTrainingAndAssessments(appId)).isTrue();

        // Retake after pass is rejected
        mvc.perform(post("/api/v1/me/listener-applications/" + appId + "/assessment-attempts")
                        .header("Authorization", "Bearer " + applicantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assessmentId\":\"" + assessmentId + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ASSESSMENT_ALREADY_PASSED"));

        // Admin with training.manage + MFA can publish new module version
        mvc.perform(post("/api/v1/admin/training-modules/" + conductModuleId + "/versions")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":\"1.1\",\"title\":\"Code of Conduct v1.1\",\"contentMarkdown\":\"Updated rules\",\"deactivatePriorVersions\":false,\"reason\":\"Annual refresh\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value("1.1"));
    }

    private UUID createDraftApplication(UUID userId) {
        UUID langId = catalogContract.listActiveLanguages().getFirst().id();
        UUID intentId = catalogContract.listActiveIntents().getFirst().id();
        UUID styleId = catalogContract.listActiveListeningStyles().getFirst().id();
        UUID avatarId = catalogContract.listActiveAvatars().getFirst().id();
        return applicationService.createOrGetOpenApplication(
                userId, 24, "ListenerTrain", "Supportive peer listener.", avatarId, "Weekdays 6-9pm",
                List.of(langId), List.of(), List.of(intentId), List.of(styleId), List.of()).id();
    }

    private UUID createActiveUser(String phone) {
        var user = userAccountService.findOrCreateOnboardingUser(phone);
        onboardingService.attestAdult(user.id(), true);
        onboardingService.acceptConsents(user.id(), List.of(
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.TERMS, "1.0"),
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.PRIVACY, "1.0"),
                new UserOnboardingService.PolicyAcceptanceItem(PolicyKind.COMMUNITY_GUIDELINES, "1.0")));
        onboardingService.completeOnboarding(user.id());
        return user.id();
    }

    private String issueJwt(UUID userId, String scope, boolean mfaVerified) {
        var refreshed = userAccountService.findById(userId).orElseThrow();
        var session = sessionRepository.save(new AuthSessionEntity(
                UUID.randomUUID(), userId, "test", refreshed.eligibilityVersion(), Instant.now()));
        return jwtCodec.issueAccessToken(userId, session.getId(), refreshed.eligibilityVersion(), scope, mfaVerified);
    }
}
