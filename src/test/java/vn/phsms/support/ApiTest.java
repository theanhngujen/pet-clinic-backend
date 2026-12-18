package vn.phsms.support;

import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;
import vn.phsms.support.fakes.FakeFirebaseTokenVerifier;
import vn.phsms.support.fakes.FakePayOs;
import vn.phsms.support.fakes.FakePushSender;

/**
 * Base for every behaviour test: boots the running application against PostgreSQL in Testcontainers and drives it
 * only over HTTP through {@link #api}. The database is initialised by the real roles script, so Flyway runs as the
 * owner role and the application connects as the app and jobs roles, exactly as in production.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
@AutoConfigureRestTestClient
@Import(ApiTestConfiguration.class)
public abstract class ApiTest {

    /** The instant the fake clock starts at in every test: 09:00 in Vietnam on a Monday. */
    protected static final Instant DEFAULT_NOW = Instant.parse("2026-06-01T02:00:00Z");

    private static final String OWNER_PASSWORD = "owner-test-password";
    private static final String APP_PASSWORD = "app-test-password";
    private static final String JOBS_PASSWORD = "jobs-test-password";

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(PostgresImage.NAME)
            .withDatabaseName("phsms")
            .withCopyFileToContainer(
                    MountableFile.forHostPath("deploy/postgres/initdb/01-roles.sh", 0755),
                    "/docker-entrypoint-initdb.d/01-roles.sh")
            .withEnv("PHSMS_DB_OWNER_PASSWORD", OWNER_PASSWORD)
            .withEnv("PHSMS_DB_APP_PASSWORD", APP_PASSWORD)
            .withEnv("PHSMS_DB_JOBS_PASSWORD", JOBS_PASSWORD);

    static {
        // One container for the whole test run; Testcontainers' Ryuk removes it when the JVM exits.
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("PHSMS_DB_URL", POSTGRES::getJdbcUrl);
        registry.add("PHSMS_DB_OWNER_PASSWORD", () -> OWNER_PASSWORD);
        registry.add("PHSMS_DB_APP_PASSWORD", () -> APP_PASSWORD);
        registry.add("PHSMS_DB_JOBS_PASSWORD", () -> JOBS_PASSWORD);
    }

    protected RestTestClient api;
    protected MutableClock clock;
    protected FakePayOs payOs;
    protected FakeFirebaseTokenVerifier firebaseTokenVerifier;
    protected FakePushSender pushSender;

    /** Takes the client and the fakes from the application context and puts every fake back in its initial state. */
    @BeforeEach
    void setUpApiAndFakes(
            @Autowired RestTestClient api,
            @Autowired MutableClock clock,
            @Autowired FakePayOs payOs,
            @Autowired FakeFirebaseTokenVerifier firebaseTokenVerifier,
            @Autowired FakePushSender pushSender) {
        this.api = api;
        this.clock = clock;
        this.payOs = payOs;
        this.firebaseTokenVerifier = firebaseTokenVerifier;
        this.pushSender = pushSender;
        clock.set(DEFAULT_NOW);
        payOs.reset();
        firebaseTokenVerifier.reset();
        pushSender.reset();
    }
}
