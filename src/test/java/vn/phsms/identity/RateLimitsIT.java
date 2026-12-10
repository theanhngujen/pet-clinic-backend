package vn.phsms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.support.Fixtures.freshPhone;
import static vn.phsms.support.Fixtures.login;
import static vn.phsms.support.Fixtures.registration;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import vn.phsms.support.Api;
import vn.phsms.support.ApiIT;

/**
 * Production rate limits (SDS 06 §9, NFR-SEC-06), each test from its own client address.
 */
@Tag("NFR-SEC-06")
class RateLimitsIT extends ApiIT {

    private static final AtomicInteger HOST = new AtomicInteger(10);

    private static String newClientIp() {
        return "203.0.113." + HOST.incrementAndGet();
    }

    private Api.Response from(String ip, String path, String body) {
        return api.send("POST", path, body, Map.of("X-Forwarded-For", ip));
    }

    @Test
    @Tag("TC-SEC-060")
    void tc_sec_060_eleventhSignInPerMinuteFromOneAddressIsRefused() {
        String ip = newClientIp();
        for (int i = 1; i <= 10; i++) {
            var allowed = from(ip, "/auth/login", login(freshPhone(), "x"));
            assertThat(allowed.status()).as("attempt %s", i).isEqualTo(401);
            assertThat(allowed.header("RateLimit-Limit")).isEqualTo("10");
            assertThat(allowed.header("RateLimit-Remaining")).isEqualTo(String.valueOf(10 - i));
        }

        var refused = from(ip, "/auth/login", login(freshPhone(), "x")).conformsTo("login");
        assertThat(refused.status()).isEqualTo(429);
        assertThat(refused.json().get("code").asText()).isEqualTo("RATE_LIMITED");
        assertThat(refused.header("RateLimit-Remaining")).isEqualTo("0");
        assertThat(Long.parseLong(refused.header("Retry-After"))).isBetween(1L, 60L);
        assertThat(refused.header("RateLimit-Reset")).isEqualTo(refused.header("Retry-After"));

        assertThat(from(newClientIp(), "/auth/login", login(freshPhone(), "x")).status())
                .as("other addresses are not affected").isEqualTo(401);
        clock.advance(Duration.ofMinutes(1));
        assertThat(from(ip, "/auth/login", login(freshPhone(), "x")).status()).isEqualTo(401);
    }

    @Test
    @Tag("TC-SEC-061")
    void tc_sec_061_sixthCodeToOnePhoneWithinAnHourIsRefused() {
        String ip = newClientIp();
        String phone = freshPhone();
        for (int i = 1; i <= 5; i++) {
            assertThat(from(ip, "/auth/register", registration(phone)).status()).as("send %s", i).isEqualTo(201);
            clock.advance(Duration.ofSeconds(60));
        }

        var refused = from(ip, "/auth/register", registration(phone)).conformsTo("register");
        assertThat(refused.status()).isEqualTo(429);
        assertThat(refused.json().get("code").asText()).isEqualTo("RATE_LIMITED");
        assertThat(messages.countSentTo(phone)).isEqualTo(5);
    }

    @Test
    @Tag("TC-SEC-061")
    void tc_sec_061_twentyFirstCodeFromOneAddressWithinAnHourIsRefused() {
        String ip = newClientIp();
        for (int i = 1; i <= 20; i++) {
            assertThat(from(ip, "/auth/register", registration(freshPhone())).status()).as("send %s", i).isEqualTo(201);
        }

        String phone = freshPhone();
        var refused = from(ip, "/auth/register", registration(phone)).conformsTo("register");
        assertThat(refused.status()).isEqualTo(429);
        assertThat(messages.countSentTo(phone)).isZero();
    }
}
