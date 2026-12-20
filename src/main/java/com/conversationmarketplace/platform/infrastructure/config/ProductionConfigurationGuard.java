package com.conversationmarketplace.platform.infrastructure.config;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;

/** Refuse unsafe production overrides; this does not replace deployment security review. */
public class ProductionConfigurationGuard implements EnvironmentPostProcessor {
    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        validate(environment);
    }

    public static void validate(Environment environment) {
        if (!environment.acceptsProfiles(Profiles.of("prod"))) return;
        require(!environment.acceptsProfiles(Profiles.of("local", "test")), "Production cannot use local/test profiles");
        require(!environment.getProperty("springdoc.api-docs.enabled", Boolean.class, false), "Production API docs must be disabled");
        require(!environment.getProperty("springdoc.swagger-ui.enabled", Boolean.class, false), "Production Swagger UI must be disabled");
        require("validate".equals(environment.getProperty("spring.jpa.hibernate.ddl-auto")), "Production Hibernate must validate schema");
        require(environment.getProperty("spring.flyway.clean-disabled", Boolean.class, false), "Production Flyway clean must be disabled");
        require(!environment.getProperty("spring.flyway.baseline-on-migrate", Boolean.class, true), "Production implicit baselining is forbidden");
        require(environment.getProperty("spring.data.redis.ssl.enabled", Boolean.class, false), "Production Redis requires TLS");
        require(verifiedPostgresTls(environment.getProperty("spring.datasource.url", "")), "Production PostgreSQL requires verified TLS");
        require(!environment.getProperty("spring.datasource.username", "").equals(environment.getProperty("spring.flyway.user", "")), "Runtime and migration database users must differ");
    }

    private static boolean verifiedPostgresTls(String url) {
        if (!url.startsWith("jdbc:postgresql://")) return false;
        try {
            String query = java.net.URI.create(url.substring("jdbc:".length())).getRawQuery();
            if (query == null) return false;
            var modes = java.util.Arrays.stream(query.split("&"))
                    .filter(parameter -> parameter.startsWith("sslmode=")).toList();
            return modes.size() == 1 && modes.getFirst().equals("sslmode=verify-full");
        } catch (IllegalArgumentException exception) { return false; }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
