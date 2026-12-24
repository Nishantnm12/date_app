package com.conversationmarketplace.platform.infrastructure.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.env.MockEnvironment;
import static org.assertj.core.api.Assertions.*;

class ProductionConfigurationGuardTest {
    @Test void acceptsVerifiedProductionConfiguration() {
        assertThatCode(() -> ProductionConfigurationGuard.validate(safe())).doesNotThrowAnyException();
    }
    @Test void permitsLocalDevelopmentConfiguration() {
        MockEnvironment environment = new MockEnvironment(); environment.setActiveProfiles("local");
        assertThatCode(() -> ProductionConfigurationGuard.validate(environment)).doesNotThrowAnyException();
    }
    @Test void rejectsMixedProfiles() {
        MockEnvironment environment = safe(); environment.setActiveProfiles("prod", "local");
        assertThatIllegalStateException().isThrownBy(() -> ProductionConfigurationGuard.validate(environment));
    }
    @ParameterizedTest
    @CsvSource({"springdoc.api-docs.enabled,true", "springdoc.swagger-ui.enabled,true",
            "spring.jpa.hibernate.ddl-auto,update", "spring.flyway.clean-disabled,false",
            "spring.flyway.baseline-on-migrate,true", "spring.data.redis.ssl.enabled,false",
            "spring.datasource.url,jdbc:postgresql://db/marketplace",
            "spring.datasource.url,jdbc:postgresql://db/marketplace?sslmode=disable&hint=sslmode=verify-full",
            "spring.datasource.url,jdbc:postgresql://db/marketplace?sslmode=verify-full&sslmode=disable", "spring.datasource.username,marketplace_migrator"})
    void rejectsUnsafeOverride(String key, String value) {
        MockEnvironment environment = safe().withProperty(key, value);
        assertThatIllegalStateException().isThrownBy(() -> ProductionConfigurationGuard.validate(environment));
    }
    @Test void rejectsUnsafeProductionBeforeAnyDatabaseConnectionIsCreated() {
        var application = new org.springframework.boot.SpringApplication(com.conversationmarketplace.MarketplaceApplication.class);
        application.setWebApplicationType(org.springframework.boot.WebApplicationType.NONE);
        assertThatThrownBy(() -> application.run("--spring.profiles.active=prod", "--springdoc.api-docs.enabled=true"))
                .hasStackTraceContaining("Production API docs must be disabled");
    }
    @Test void devAdaptersAreExcludedFromProdProfile() throws Exception {
        for (String className : java.util.List.of(
                "com.conversationmarketplace.identity.infrastructure.LocalSmsSender",
                "com.conversationmarketplace.verification.infrastructure.LocalDevKycProviderAdapter",
                "com.conversationmarketplace.listenerprofiles.infrastructure.LocalDevVoiceStorageAdapter",
                "com.conversationmarketplace.rtc.infrastructure.LocalDevRtcProviderAdapter")) {
            Class<?> clazz = Class.forName(className);
            org.springframework.context.annotation.Profile profile = clazz.getAnnotation(org.springframework.context.annotation.Profile.class);
            assertThat(profile).as(className).isNotNull();
            assertThat(profile.value()).containsExactly("!prod");
        }
    }
    private MockEnvironment safe() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.jpa.hibernate.ddl-auto", "validate")
                .withProperty("spring.flyway.clean-disabled", "true")
                .withProperty("spring.flyway.baseline-on-migrate", "false")
                .withProperty("spring.data.redis.ssl.enabled", "true")
                .withProperty("spring.datasource.url", "jdbc:postgresql://db/marketplace?sslmode=verify-full")
                .withProperty("spring.datasource.username", "marketplace_app")
                .withProperty("spring.flyway.user", "marketplace_migrator");
        environment.setActiveProfiles("prod"); return environment;
    }
}
