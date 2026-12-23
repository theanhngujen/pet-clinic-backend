package vn.phsms.billing.payos;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The PayOS payment channel transfers arrive at. {@code checksumKey} signs what we and PayOS send each other. The
 * checkout page leads the Customer to {@code returnUrl} once they paid or gave up.
 */
@ConfigurationProperties("phsms.payos")
record PayOsSettings(URI baseUrl, String clientId, String apiKey, String checksumKey, URI returnUrl) {}
