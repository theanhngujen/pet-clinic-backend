package vn.phsms.support;

import java.util.Arrays;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationVersion;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * A database of its own that ran every migration before one, for a test of what that migration does to records that
 * exist already: the database of {@link ApiTest} is empty when it is migrated. The test inserts the records, runs the
 * migration and reads them again. Migrations after it never run, so a later one does not break the test.
 */
public final class DatabaseBeforeMigration implements AutoCloseable {

    private final PostgreSQLContainer postgres;
    private final DriverManagerDataSource asOwner;
    private final MigrationVersion migration;

    private DatabaseBeforeMigration(PostgreSQLContainer postgres, String fileName) {
        this.postgres = postgres;
        this.asOwner = new DriverManagerDataSource(postgres.getJdbcUrl(), "phsms_owner", PhsmsPostgres.OWNER_PASSWORD);
        var all = Flyway.configure().dataSource(asOwner).load().info().all();
        this.migration = Arrays.stream(all)
                .filter(found -> found.getScript().equals(fileName))
                .map(MigrationInfo::getVersion)
                .findAny()
                .orElseThrow(() -> new IllegalArgumentException("No migration is named " + fileName));
        Arrays.stream(all)
                .map(MigrationInfo::getVersion)
                .filter(version -> version.compareTo(migration) < 0)
                .max(MigrationVersion::compareTo)
                .ifPresent(this::migrateTo);
    }

    /** Starts a database that ran every migration before the one with this file name. */
    public static DatabaseBeforeMigration start(String fileName) {
        var postgres = PhsmsPostgres.newContainer();
        postgres.start();
        return new DatabaseBeforeMigration(postgres, fileName);
    }

    /** Runs the migration, as the owner role like in production. */
    public void migrate() {
        migrateTo(migration);
    }

    /** Reads and writes every table, as the owner role. */
    public JdbcClient jdbc() {
        return JdbcClient.create(asOwner);
    }

    private void migrateTo(MigrationVersion target) {
        Flyway.configure().dataSource(asOwner).target(target).load().migrate();
    }

    @Override
    public void close() {
        postgres.stop();
    }
}
