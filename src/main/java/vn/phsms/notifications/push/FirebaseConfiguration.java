package vn.phsms.notifications.push;

import com.google.auth.oauth2.ServiceAccountCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The Firebase Admin SDK, which sends push notifications as a service account of the Firebase project. */
@Configuration(proxyBeanMethods = false)
class FirebaseConfiguration {

    /** A notification is sent while a database transaction is open, so an unanswered request must not hold it long. */
    private static final int TIMEOUT_MILLIS = (int) Duration.ofSeconds(5).toMillis();

    /** The SDK keeps its apps in a static registry, so each application context names its own. */
    @Bean(destroyMethod = "delete")
    FirebaseApp firebaseApp(
            @Value("${phsms.firebase.project-id}") String projectId,
            @Value("${phsms.firebase.service-account}") String serviceAccount) {
        var options = FirebaseOptions.builder()
                .setProjectId(projectId)
                .setCredentials(parse(serviceAccount))
                .setConnectTimeout(TIMEOUT_MILLIS)
                .setReadTimeout(TIMEOUT_MILLIS)
                .setWriteTimeout(TIMEOUT_MILLIS)
                .build();
        return FirebaseApp.initializeApp(options, "phsms-" + UUID.randomUUID());
    }

    @Bean
    FirebaseMessaging firebaseMessaging(FirebaseApp firebaseApp) {
        return FirebaseMessaging.getInstance(firebaseApp);
    }

    // The parse error is dropped on purpose: its message could echo key material.
    @SuppressWarnings("PMD.PreserveStackTrace")
    private static ServiceAccountCredentials parse(String serviceAccount) {
        try {
            return ServiceAccountCredentials.fromStream(
                    new ByteArrayInputStream(serviceAccount.getBytes(StandardCharsets.UTF_8)));
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException(
                    "phsms.firebase.service-account is not the JSON key of a Google service account");
        }
    }
}
