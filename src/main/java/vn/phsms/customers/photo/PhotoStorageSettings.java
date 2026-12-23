package vn.phsms.customers.photo;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where photos are stored. The application reaches the storage at {@code endpoint} and clients at
 * {@code publicEndpoint}, which differ when the application runs in a container beside it.
 */
@ConfigurationProperties("phsms.photo-storage")
record PhotoStorageSettings(
        URI endpoint, URI publicEndpoint, String region, String bucket, String accessKey, String secretKey) {}
