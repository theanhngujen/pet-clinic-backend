package vn.phsms.shared.photo;

import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import vn.phsms.shared.PhotoStorage;

/**
 * {@link PhotoStorage} and its clients of S3-compatible object storage. Both name the bucket in the path, which MinIO
 * needs.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PhotoStorageSettings.class)
class PhotoStorageConfiguration {

    /** For one request, with the attempts the SDK makes to repeat it. */
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    @Bean
    S3Client photoStorageClient(PhotoStorageSettings settings) {
        return S3Client.builder()
                .endpointOverride(settings.endpoint())
                .region(Region.of(settings.region()))
                .credentialsProvider(credentials(settings))
                .forcePathStyle(true)
                .overrideConfiguration(configuration -> configuration.apiCallTimeout(TIMEOUT))
                .build();
    }

    /** Signs URLs for clients without calling the storage. The host is signed too, so it is the public one. */
    @Bean
    S3Presigner photoUrlSigner(PhotoStorageSettings settings) {
        return S3Presigner.builder()
                .endpointOverride(settings.publicEndpoint())
                .region(Region.of(settings.region()))
                .credentialsProvider(credentials(settings))
                .serviceConfiguration(
                        S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    @Bean
    PhotoStorage photoStorage(S3Client storage, S3Presigner signer, PhotoStorageSettings settings) {
        return new PhotoStorage(storage, signer, settings.bucket());
    }

    private static StaticCredentialsProvider credentials(PhotoStorageSettings settings) {
        return StaticCredentialsProvider.create(AwsBasicCredentials.create(settings.accessKey(), settings.secretKey()));
    }
}
