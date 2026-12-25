package vn.phsms.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/** PostgreSQL in Testcontainers with the roles of production, made by the real roles script. */
final class PhsmsPostgres {

    static final String OWNER_PASSWORD = "owner-test-password";
    static final String APP_PASSWORD = "app-test-password";
    static final String JOBS_PASSWORD = "jobs-test-password";

    private PhsmsPostgres() {}

    /** A container that is not started yet, with an empty database. */
    static PostgreSQLContainer newContainer() {
        connectToDockerOneProcessAtATime();
        return new PostgreSQLContainer(PostgresImage.NAME)
                .withDatabaseName("phsms")
                .withCopyFileToContainer(
                        MountableFile.forHostPath("deploy/postgres/initdb/01-roles.sh", 0755),
                        "/docker-entrypoint-initdb.d/01-roles.sh")
                .withEnv("PHSMS_DB_OWNER_PASSWORD", OWNER_PASSWORD)
                .withEnv("PHSMS_DB_APP_PASSWORD", APP_PASSWORD)
                .withEnv("PHSMS_DB_JOBS_PASSWORD", JOBS_PASSWORD);
    }

    /**
     * Connects Testcontainers to Docker while no other test process does: on Windows, processes that connect at the
     * same moment may find no Docker environment, which fails every test of the process.
     */
    private static void connectToDockerOneProcessAtATime() {
        try (var channel = FileChannel.open(
                        Path.of("target", "docker-connection.lock"),
                        StandardOpenOption.CREATE,
                        StandardOpenOption.WRITE);
                var _ = channel.lock()) {
            DockerClientFactory.instance().client();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot take turns connecting to Docker", e);
        }
    }
}
