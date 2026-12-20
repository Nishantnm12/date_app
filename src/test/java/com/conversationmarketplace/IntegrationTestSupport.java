package com.conversationmarketplace;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.utility.DockerImageName;
import java.io.IOException;
import java.net.ServerSocket;
import java.util.stream.Stream;

/** Real dependencies. Host networking is an explicit workaround for hosts lacking veth support. */
public abstract class IntegrationTestSupport {
    private static final boolean HOST_NETWORK = Boolean.getBoolean("marketplace.tests.host-network");
    private static final int POSTGRES_PORT = HOST_NETWORK ? freePort() : 5432;
    private static final int REDIS_PORT = HOST_NETWORK ? freePort() : 6379;
    protected static final PostgreSQLContainer<?> POSTGRES = postgres();
    protected static final GenericContainer<?> REDIS = redis();
    static {
        if (HOST_NETWORK && !"true".equalsIgnoreCase(System.getenv("TESTCONTAINERS_RYUK_DISABLED"))) {
            throw new IllegalStateException("Host-network tests require TESTCONTAINERS_RYUK_DISABLED=true and JVM cleanup hooks");
        }
        if (HOST_NETWORK) {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try { REDIS.stop(); } finally { POSTGRES.stop(); }
            }, "host-network-test-container-cleanup"));
        }
        Startables.deepStart(Stream.of(POSTGRES, REDIS)).join();
    }

    private static PostgreSQLContainer<?> postgres() {
        PostgreSQLContainer<?> container = HOST_NETWORK
                ? new HostPostgres(POSTGRES_PORT)
                : new PostgreSQLContainer<>(DockerImageName.parse("postgres:17.7-alpine"));
        container.withDatabaseName("marketplace").withUsername("marketplace_owner").withPassword("test_owner_only")
                .withInitScript("db/test-roles.sql");
        if (HOST_NETWORK) container.withExposedPorts().withNetworkMode("host").withEnv("PGPORT", Integer.toString(POSTGRES_PORT))
                .withCommand("postgres", "-p", Integer.toString(POSTGRES_PORT), "-c", "listen_addresses=127.0.0.1");
        return container;
    }

    private static GenericContainer<?> redis() {
        GenericContainer<?> container = HOST_NETWORK
                ? new HostRedis(REDIS_PORT)
                : new GenericContainer<>(DockerImageName.parse("redis:7.4.7-alpine"));
        container.withExposedPorts(6379);
        if (HOST_NETWORK) {
            container.withExposedPorts().withNetworkMode("host").withCommand("redis-server", "--requirepass", "test_redis_only",
                    "--port", Integer.toString(REDIS_PORT), "--bind", "127.0.0.1")
                    .waitingFor(Wait.forLogMessage(".*Ready to accept connections.*", 1));
        } else container.withCommand("redis-server", "--requirepass", "test_redis_only");
        return container;
    }

    private static final class HostPostgres extends PostgreSQLContainer<HostPostgres> {
        private final int port;
        HostPostgres(int port) { super(DockerImageName.parse("postgres:17.7-alpine")); this.port = port; }
        @Override public Integer getMappedPort(int originalPort) { return port; }
        @Override public String getHost() { return "127.0.0.1"; }
    }
    private static final class HostRedis extends GenericContainer<HostRedis> {
        private final int port;
        HostRedis(int port) { super(DockerImageName.parse("redis:7.4.7-alpine")); this.port = port; }
        @Override public Integer getMappedPort(int originalPort) { return port; }
        @Override public String getHost() { return "127.0.0.1"; }
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0, 0, java.net.InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        } catch (IOException exception) { throw new IllegalStateException("Cannot reserve test port", exception); }
    }

    @DynamicPropertySource
    static void dependencies(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "marketplace_app");
        registry.add("spring.datasource.password", () -> "test_application_only");
        registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        registry.add("spring.flyway.user", () -> "marketplace_migrator");
        registry.add("spring.flyway.password", () -> "test_migration_only");
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("spring.data.redis.password", () -> "test_redis_only");
    }
}
