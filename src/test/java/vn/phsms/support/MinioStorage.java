package vn.phsms.support;

import java.net.URI;
import java.util.Map;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.lifecycle.Startable;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/** Object storage in Testcontainers with the bucket for Pet photos, as docker-compose.yml sets it up locally. */
final class MinioStorage implements Startable {

    private static final int PORT = 9000;
    private static final String BUCKET = "phsms-test";
    private static final String ACCESS_KEY = "storage-test-user";
    private static final String SECRET_KEY = "storage-test-password";

    private final GenericContainer<?> container = new GenericContainer<>(MinioImage.NAME)
            .withCommand("server", "/data")
            .withEnv("MINIO_ROOT_USER", ACCESS_KEY)
            .withEnv("MINIO_ROOT_PASSWORD", SECRET_KEY)
            .withExposedPorts(PORT)
            .waitingFor(Wait.forHttp("/minio/health/ready").forPort(PORT));

    @Override
    public void start() {
        container.start();
        try (var storage = S3Client.builder()
                .endpointOverride(URI.create(endpoint()))
                .region(Region.US_EAST_1)
                .forcePathStyle(true)
                .credentialsProvider(
                        StaticCredentialsProvider.create(AwsBasicCredentials.create(ACCESS_KEY, SECRET_KEY)))
                .build()) {
            storage.createBucket(bucket -> bucket.bucket(BUCKET));
        }
    }

    @Override
    public void stop() {
        container.stop();
    }

    /** The settings with which the application reaches this storage. */
    Map<String, String> environment() {
        return Map.of(
                "PHSMS_STORAGE_ENDPOINT", endpoint(),
                "PHSMS_STORAGE_BUCKET", BUCKET,
                "PHSMS_STORAGE_ACCESS_KEY", ACCESS_KEY,
                "PHSMS_STORAGE_SECRET_KEY", SECRET_KEY);
    }

    private String endpoint() {
        return "http://" + container.getHost() + ":" + container.getMappedPort(PORT);
    }
}
