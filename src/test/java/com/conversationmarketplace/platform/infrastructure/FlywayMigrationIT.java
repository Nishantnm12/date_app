package com.conversationmarketplace.platform.infrastructure;

import com.conversationmarketplace.IntegrationTestSupport;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;

class FlywayMigrationIT extends IntegrationTestSupport {
    @Test void cleanInstallThenUpgradePreservesEventsAndDetectsChecksumDrift() throws Exception {
        String database = "upgrade_" + UUID.randomUUID().toString().replace("-", "");
        try (var connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             var statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + database + " OWNER marketplace_migrator");
        }
        String url = "jdbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432) + "/" + database;
        Flyway versionOne = Flyway.configure().dataSource(url, "marketplace_migrator", "test_migration_only")
                .schemas("platform").defaultSchema("platform").target("1").cleanDisabled(true).load();
        assertThat(versionOne.migrate().migrationsExecuted).isEqualTo(1);
        UUID id = UUID.randomUUID();
        try (var connection = DriverManager.getConnection(url, "marketplace_app", "test_application_only");
             var statement = connection.prepareStatement("insert into platform.outbox_events(id, aggregate_type, aggregate_id, event_type, payload, occurred_at) values (?, 'upgrade', ?, 'test', '{}'::jsonb, now())")) {
            statement.setObject(1, id); statement.setObject(2, UUID.randomUUID()); statement.executeUpdate();
        }
        Flyway latest = Flyway.configure().dataSource(url, "marketplace_migrator", "test_migration_only")
                .schemas("platform").defaultSchema("platform").cleanDisabled(true).load();
        assertThat(latest.migrate().migrationsExecuted).isGreaterThanOrEqualTo(1);
        assertThat(latest.validateWithResult().validationSuccessful).isTrue();
        assertThat(latest.migrate().migrationsExecuted).isZero();
        assertThatThrownBy(latest::clean).isInstanceOf(org.flywaydb.core.api.FlywayException.class);
        try (var connection = DriverManager.getConnection(url, "marketplace_migrator", "test_migration_only");
             var statement = connection.createStatement()) {
            try (var result = statement.executeQuery("select count(*) from platform.outbox_events where id='" + id + "'")) {
                assertThat(result.next()).isTrue(); assertThat(result.getInt(1)).isEqualTo(1);
            }
            try (var result = statement.executeQuery("select count(*) from pg_indexes where schemaname='platform' and indexname='outbox_pending_delivery_idx'")) {
                assertThat(result.next()).isTrue(); assertThat(result.getInt(1)).isEqualTo(1);
            }
            statement.executeUpdate("update platform.flyway_schema_history set checksum=0 where version='1'");
        }
        assertThat(latest.validateWithResult().validationSuccessful).isFalse();
    }
}
