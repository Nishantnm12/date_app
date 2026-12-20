package com.conversationmarketplace.platform.api;

import com.conversationmarketplace.IntegrationTestSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Import(HttpContractIT.Fixtures.class)
@ExtendWith(OutputCaptureExtension.class)
class HttpContractIT extends IntegrationTestSupport {
    @Autowired MockMvc mvc;

    @Test void unauthenticatedRequestsReceiveSafeProblemAndServerCorrelationId() throws Exception {
        var result = mvc.perform(get("/api/v1/private").header("X-Request-Id", "attacker-input").header("Authorization", "Bearer private-token"))
                .andExpect(status().isUnauthorized()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
                .andExpect(header().exists("X-Request-Id")).andReturn();
        String requestId = result.getResponse().getHeader("X-Request-Id");
        assertThatCode(() -> java.util.UUID.fromString(requestId)).doesNotThrowAnyException();
        assertThat(result.getResponse().getContentAsString()).contains(requestId).doesNotContain("private-token", "attacker-input");
        assertThat(result.getRequest().getSession(false)).isNull();
    }
    @Test void publicProbesCheckRealDependenciesWithoutExposingDetails() throws Exception {
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP")).andExpect(jsonPath("$.components").doesNotExist());
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isUnauthorized());
    }
    @Test void documentationIsNotPublicByDefault() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isUnauthorized());
    }
    @Test @WithMockUser void invalidFieldsDoNotEchoRejectedSecrets(CapturedOutput output) throws Exception {
        mvc.perform(post("/api/v1/_test/validation").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"\",\"secret\":\"sensitive-user-value\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.violations[0].field").value("displayName"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("sensitive-user-value"))));
        assertThat(output.getAll()).doesNotContain("sensitive-user-value");
    }
    @Test @WithMockUser void malformedJsonIsSafe() throws Exception {
        mvc.perform(post("/api/v1/_test/validation").contentType(MediaType.APPLICATION_JSON).content("{private"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("private"))));
    }
    @Test @WithMockUser void unknownJsonFieldsAreRejected() throws Exception {
        mvc.perform(post("/api/v1/_test/validation").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"alias\",\"secret\":\"x\",\"role\":\"SUPER_ADMIN\"}"))
                .andExpect(status().isBadRequest());
    }
    @Test @WithMockUser void unexpectedFailureDoesNotLeakExceptionOrLogSecrets(CapturedOutput output) throws Exception {
        mvc.perform(get("/api/v1/_test/failure")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("hidden-db-password"))));
        assertThat(output.getAll()).doesNotContain("hidden-db-password");
    }
    @Test @WithMockUser void requestLogsUseRouteTemplateAndOmitQueryHeadersAndBody(CapturedOutput output) throws Exception {
        mvc.perform(get("/api/v1/_test/resources/private-path-token").queryParam("phone", "private-phone")
                        .header("Authorization", "Bearer private-header-token"))
                .andExpect(status().isOk());
        assertThat(output.getAll()).contains("/api/v1/_test/resources/{id}")
                .doesNotContain("private-path-token", "private-phone", "private-header-token");
        assertThat(org.slf4j.MDC.get("requestId")).isNull();
    }
    @Test @WithMockUser void missingPermissionProducesForbiddenProblem() throws Exception {
        mvc.perform(get("/api/v1/_test/privileged")).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }
    @Test @WithMockUser(authorities="platform:probe") void permissionAuthorizesOnlyInTestSecurityContext() throws Exception {
        mvc.perform(get("/api/v1/_test/privileged")).andExpect(status().isOk());
    }
    @Test @WithMockUser void authenticatedMissingRouteUsesConsistentNotFoundProblem() throws Exception {
        mvc.perform(get("/api/v1/nonexistent")).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
    @TestConfiguration static class Fixtures {
        @Bean TestController testController() { return new TestController(); }
    }
    @org.springframework.boot.test.context.TestComponent
    @RestController @RequestMapping("/api/v1/_test")
    static class TestController {
        @PostMapping("/validation") Map<String,String> validate(@RequestBody @Valid Input input) { return Map.of("displayName", input.displayName()); }
        @GetMapping("/failure") void failure() { throw new IllegalStateException("hidden-db-password"); }
        @GetMapping("/resources/{id}") Map<String,String> resource() { return Map.of("status", "ok"); }
        @PreAuthorize("hasAuthority('platform:probe')") @GetMapping("/privileged") Map<String,String> privileged() { return Map.of("status", "ok"); }
    }
    record Input(@NotBlank String displayName, String secret) { }
}
