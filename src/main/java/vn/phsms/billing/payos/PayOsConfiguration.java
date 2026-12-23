package vn.phsms.billing.payos;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** The HTTP client of the PayOS API. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PayOsSettings.class)
class PayOsConfiguration {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    /** PayOS asks the bank for some links, so an answer may take longer than a connection. */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    @Bean
    RestClient payOsRestClient(PayOsSettings settings) {
        var requests = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requests.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder()
                .requestFactory(requests)
                .baseUrl(settings.baseUrl())
                .defaultHeader("x-client-id", settings.clientId())
                .defaultHeader("x-api-key", settings.apiKey())
                .build();
    }
}
