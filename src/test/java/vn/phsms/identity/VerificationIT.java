package vn.phsms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.support.Fixtures.freshPhone;
import static vn.phsms.support.Fixtures.registration;

import java.time.Duration;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import vn.phsms.support.ApiIT;

/** FR-AUTH-002 Verify contact channel. */
@Tag("FR-AUTH-002")
class VerificationIT extends ApiIT {

    private String register(String phone) {
        return api.post("/auth/register", registration(phone)).json().get("challengeId").asText();
    }

    private vn.phsms.support.Api.Response confirm(String challengeId, String code) {
        return api.post("/auth/verifications/" + challengeId + "/confirm", "{\"code\":\"" + code + "\"}")
                .conformsTo("confirmVerification");
    }

    @Test
    void at_fr_auth_002_ac1_validCodeVerifiesAndCannotBeReused() {
        String phone = freshPhone();
        String challenge = register(phone);
        String code = sentCode(phone);

        assertThat(confirm(challenge, code).status()).isEqualTo(204);

        var reuse = confirm(challenge, code);
        assertThat(reuse.status()).isEqualTo(422);
        assertThat(reuse.json().get("code").asText()).isEqualTo("OTP_INVALID");
    }

    @Test
    @Tag("NFR-SEC-06")
    void tc_sec_052_codeValidUntilFiveMinutes() {
        String phone = freshPhone();
        String challenge = register(phone);
        clock.advance(Duration.ofMinutes(5).minusSeconds(1));

        assertThat(confirm(challenge, sentCode(phone)).status()).isEqualTo(204);
    }

    @Test
    @Tag("NFR-SEC-06")
    void tc_sec_052_codeExpiredAfterFiveMinutes() {
        String phone = freshPhone();
        String challenge = register(phone);
        clock.advance(Duration.ofMinutes(5).plusSeconds(1));

        var expired = confirm(challenge, sentCode(phone));
        assertThat(expired.status()).isEqualTo(422);
        assertThat(expired.json().get("code").asText()).isEqualTo("OTP_EXPIRED");
    }

    @Test
    @Tag("NFR-SEC-06")
    void tc_sec_052_at_fr_auth_002_ac2_sixthAttemptRejectedEvenWithRightCode() {
        String phone = freshPhone();
        String challenge = register(phone);
        String wrong = sentCode(phone).equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            assertThat(confirm(challenge, wrong).json().get("code").asText()).isEqualTo("OTP_INVALID");
        }

        var sixth = confirm(challenge, sentCode(phone));
        assertThat(sixth.status()).isEqualTo(422);
        assertThat(sixth.json().get("code").asText()).isEqualTo("OTP_ATTEMPTS_EXCEEDED");

        // A cooldown applies before a new code can be requested (FR-AUTH-002 AC2).
        clock.advance(Duration.ofMinutes(2));
        var tooSoon = api.post("/auth/register", registration(phone)).conformsTo("register");
        assertThat(tooSoon.status()).isEqualTo(429);
        assertThat(Long.parseLong(tooSoon.header("Retry-After"))).isEqualTo(13 * 60);
        clock.advance(Duration.ofMinutes(13));
        assertThat(api.post("/auth/register", registration(phone)).status()).isEqualTo(201);
    }

    @Test
    @Tag("NFR-SEC-06")
    void tc_sec_052_at_fr_auth_002_ac2_newCodeOnlyAfterCooldown() {
        String phone = freshPhone();
        register(phone);
        clock.advance(Duration.ofSeconds(59));

        var early = api.post("/auth/register", registration(phone)).conformsTo("register");
        assertThat(early.status()).isEqualTo(429);
        assertThat(early.json().get("code").asText()).isEqualTo("RATE_LIMITED");
        assertThat(early.header("Retry-After")).isEqualTo("1");
        assertThat(messages.countSentTo(phone)).isEqualTo(1);

        clock.advance(Duration.ofSeconds(1));
        assertThat(api.post("/auth/register", registration(phone)).status()).isEqualTo(201);
        assertThat(messages.countSentTo(phone)).isEqualTo(2);
    }
}
