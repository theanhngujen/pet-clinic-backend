package vn.phsms.support;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import vn.phsms.messaging.InMemoryMessageChannel;

/** Running application over HTTP with a controllable clock and the in-memory message channel. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.server.port=0")
@Import(ApiIT.TestClockConfig.class)
public abstract class ApiIT extends PostgresIT {

    @Value("${local.server.port}")
    protected int port;

    @Autowired
    protected MutableClock clock;

    @Autowired
    protected InMemoryMessageChannel messages;

    protected Api api;

    private Instant clockAtStart;

    @BeforeEach
    void setUpApi() {
        api = new Api(port);
        clockAtStart = clock.instant();
    }

    /** Long clock jumps would push later tests' audit rows past the partitions created ahead. */
    @AfterEach
    void rewindClock() {
        clock.set(clockAtStart);
    }

    /** Signs in with {@link Fixtures#PASSWORD} and returns the whole answer. */
    protected Api.Response signIn(String identifier) {
        return api.post("/auth/login", Fixtures.login(identifier, Fixtures.PASSWORD));
    }

    protected static Map<String, String> bearer(Api.Response signedIn) {
        return bearer(signedIn.json().get("accessToken").asText());
    }

    protected static Map<String, String> bearer(String accessToken) {
        return Map.of("Authorization", "Bearer " + accessToken);
    }

    /** The one-time code most recently sent to {@code destination} through the message channel. */
    protected String sentCode(String destination) {
        return messages.lastSentTo(destination).orElseThrow().params().get("code");
    }

    /** Registers and verifies a new account; returns its phone, which signs in with {@link Fixtures#PASSWORD}. */
    protected String activeAccount() {
        String phone = Fixtures.freshPhone();
        String challenge = api.post("/auth/register", Fixtures.registration(phone)).json().get("challengeId").asText();
        int status = api.post("/auth/verifications/" + challenge + "/confirm",
                "{\"code\":\"" + sentCode(phone) + "\"}").status();
        if (status != 204) {
            throw new IllegalStateException("verification failed: " + status);
        }
        return phone;
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock();
        }
    }
}
