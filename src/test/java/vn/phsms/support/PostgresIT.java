package vn.phsms.support;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * One PostgreSQL 17 container per test JVM, initialised with the same role script as the
 * deployed database (deploy/postgres/initdb). The application connects as {@code phsms_app};
 * Flyway runs as {@code phsms_owner} (SDS 03 §2).
 */
public abstract class PostgresIT {

    protected static final String OWNER_PASSWORD = "owner-test-pw";
    protected static final String APP_PASSWORD = "app-test-pw";
    protected static final String JOBS_PASSWORD = "jobs-test-pw";

    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17")
            .withEnv("PHSMS_DB_OWNER_PASSWORD", OWNER_PASSWORD)
            .withEnv("PHSMS_DB_APP_PASSWORD", APP_PASSWORD)
            .withEnv("PHSMS_DB_JOBS_PASSWORD", JOBS_PASSWORD)
            .withEnv("PHSMS_DB_XREAD_PASSWORD", "xread-test-pw")
            .withCopyFileToContainer(
                    MountableFile.forHostPath("deploy/postgres/initdb/01-roles.sh", 0755),
                    "/docker-entrypoint-initdb.d/01-roles.sh");

    /** Access-token signing key for the test JVM (ES256, SDS 06 §2.2); production reads it from the secret store. */
    public static final ECKey SIGNING_KEY;

    /** Field-encryption key-encryption keys for the test JVM (SDS 06 §6): the first encrypts. */
    public static final String FIELD_ENCRYPTION_KEYS =
            "test-k2:" + java.util.Base64.getEncoder().encodeToString(new byte[32]).replace('A', 'B')
            + ",test-k1:" + java.util.Base64.getEncoder().encodeToString(new byte[32]);

    /** The frontend origin the tests send on cross-origin requests (SDS 04 §8). */
    public static final String FRONTEND_ORIGIN = "https://app.phsms.test";

    static {
        POSTGRES.start();
        try {
            SIGNING_KEY = new ECKeyGenerator(Curve.P_256).keyID("test-key-1").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "phsms_app");
        registry.add("spring.datasource.password", () -> APP_PASSWORD);
        registry.add("spring.flyway.user", () -> "phsms_owner");
        registry.add("spring.flyway.password", () -> OWNER_PASSWORD);
        registry.add("phsms.jobs.datasource.password", () -> JOBS_PASSWORD);
        registry.add("phsms.messaging.channel", () -> "in-memory");
        // Tests run the job SQL themselves; a scheduler sealing mid-test would race the assertions.
        registry.add("phsms.jobs.enabled", () -> "false");
        registry.add("phsms.security.hash-pepper", () -> "test-pepper-0123456789abcdef0123456789");
        registry.add("phsms.security.jwt.signing-jwk", SIGNING_KEY::toJSONString);
        registry.add("phsms.security.field-encryption-keys", () -> FIELD_ENCRYPTION_KEYS);
        registry.add("phsms.cors.allowed-origins", () -> FRONTEND_ORIGIN);
    }

    protected static Connection connectAs(String role, String password) throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), role, password);
    }

    protected static Connection connectAsOwner() throws SQLException {
        return connectAs("phsms_owner", OWNER_PASSWORD);
    }

    protected static Connection connectAsApp() throws SQLException {
        return connectAs("phsms_app", APP_PASSWORD);
    }
}
