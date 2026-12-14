package vn.phsms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.support.Fixtures.PASSWORD;
import static vn.phsms.support.Fixtures.freshPhone;
import static vn.phsms.support.Fixtures.login;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.nimbusds.jwt.SignedJWT;

import vn.phsms.support.Api;
import vn.phsms.support.ApiIT;

/** FR-AUTH-005 Recover password. */
@Tag("FR-AUTH-005")
class PasswordRecoveryIT extends ApiIT {

    private static final String COOKIE = "__Secure-phsms_rt";
    private static final String NEW_PASSWORD = "a brand new passphrase";

    private Api.Response requestReset(String identifier) {
        return api.post("/auth/password-resets", """
                {"identifier":"%s"}
                """.formatted(identifier).strip());
    }

    private Api.Response confirmReset(String challengeId, String code, String newPassword) {
        return api.post("/auth/password-resets/confirm", """
                {"challengeId":"%s","code":"%s","newPassword":"%s"}
                """.formatted(challengeId, code, newPassword).strip());
    }

    private Api.Response refresh(String refreshToken) {
        return api.send("POST", "/auth/refresh", null,
                Map.of("Cookie", COOKIE + "=" + refreshToken, "X-PHSMS-CSRF", "1", "Origin", FRONTEND_ORIGIN));
    }

    private static String code(Api.Response problem) {
        return problem.json().get("code").asText();
    }

    @Test
    void tc_sec_058_at_fr_auth_005_ac2_unknownAndKnownIdentifiersGetTheSameAnswer() {
        String known = activeAccount();
        String unknown = freshPhone();
        clock.advance(Duration.ofMinutes(1)); // past the resend cooldown of the registration code
        long sentBefore = messages.countSentTo(known);

        var knownAnswer = requestReset(known).conformsTo("requestPasswordReset");
        var unknownAnswer = requestReset(unknown).conformsTo("requestPasswordReset");

        for (var answer : new Api.Response[] {knownAnswer, unknownAnswer}) {
            assertThat(answer.status()).isEqualTo(202);
            assertThat(answer.json().get("channel").asText()).isEqualTo("SMS");
            assertThat(Instant.parse(answer.json().get("expiresAt").asText())).isEqualTo(clock.instant().plusSeconds(300));
        }
        assertThat(knownAnswer.json().properties().stream().map(Map.Entry::getKey).toList())
                .isEqualTo(unknownAnswer.json().properties().stream().map(Map.Entry::getKey).toList());
        assertThat(messages.countSentTo(known)).isEqualTo(sentBefore + 1);
        assertThat(messages.lastSentTo(known).orElseThrow().template()).isEqualTo("PASSWORD_RESET");
        assertThat(messages.countSentTo(unknown)).isZero();

        // Confirming the unknown one answers like a wrong code for a real account.
        var unknownConfirm = confirmReset(unknownAnswer.json().get("challengeId").asText(), "123456", NEW_PASSWORD)
                .conformsTo("confirmPasswordReset");
        var wrongCode = confirmReset(knownAnswer.json().get("challengeId").asText(),
                sentCode(known).equals("000000") ? "111111" : "000000", NEW_PASSWORD);
        assertThat(unknownConfirm.status()).isEqualTo(422);
        assertThat(code(unknownConfirm)).isEqualTo("OTP_INVALID").isEqualTo(code(wrongCode));
    }

    @Test
    void tc_sec_058_sendLimitsApplyAlikeToUnknownIdentifiers() {
        // A 429 for real accounts only would also tell which numbers exist.
        String known = activeAccount();
        String unknown = freshPhone();
        clock.advance(Duration.ofMinutes(1)); // past the cooldown of the registration code

        assertThat(requestReset(known).status()).isEqualTo(202);
        assertThat(requestReset(unknown).status()).isEqualTo(202);
        var knownAgain = requestReset(known).conformsTo("requestPasswordReset");
        var unknownAgain = requestReset(unknown).conformsTo("requestPasswordReset");

        assertThat(knownAgain.status()).isEqualTo(429).isEqualTo(unknownAgain.status());
        assertThat(knownAgain.header("Retry-After")).isEqualTo(unknownAgain.header("Retry-After"));
    }

    @Test
    void tc_sec_058_at_fr_auth_005_ac1_resetEndsEverySessionAndChangesThePassword() throws Exception {
        String phone = activeAccount();
        var laptop = signIn(phone);
        var phoneApp = signIn(phone);
        clock.advance(Duration.ofMinutes(1));

        String challenge = requestReset(phone).json().get("challengeId").asText();
        var confirmed = confirmReset(challenge, sentCode(phone), NEW_PASSWORD).conformsTo("confirmPasswordReset");

        assertThat(confirmed.status()).isEqualTo(204);
        for (var device : new Api.Response[] {laptop, phoneApp}) {
            var refreshed = refresh(device.cookieValue(COOKIE));
            assertThat(refreshed.status()).isEqualTo(401);
            assertThat(code(refreshed)).isEqualTo("SESSION_REVOKED");
            var call = api.send("GET", "/me/sessions", null, bearer(device));
            assertThat(call.status()).isEqualTo(401);
            assertThat(code(call)).isEqualTo("SESSION_REVOKED");
        }
        assertThat(api.post("/auth/login", login(phone, PASSWORD)).status()).isEqualTo(401);
        var withNew = api.post("/auth/login", login(phone, NEW_PASSWORD));
        assertThat(withNew.status()).isEqualTo(200);
        assertThat(messages.lastSentTo(phone).orElseThrow().template()).isEqualTo("PASSWORD_CHANGED");
        assertThat(messages.lastSentTo(phone).orElseThrow().params()).containsEntry("twoFactorRemoved", "false");
        String userId = SignedJWT.parse(withNew.json().get("accessToken").asText()).getJWTClaimsSet().getSubject();
        assertThat(SignInIT.auditActions(userId)).containsSubsequence("PASSWORD_RESET_REQUESTED", "PASSWORD_RESET");
    }

    @Test
    void tc_sec_058_theCodeWorksOnceAndExpires() {
        String phone = activeAccount();
        clock.advance(Duration.ofMinutes(1));
        String first = requestReset(phone).json().get("challengeId").asText();
        String firstCode = sentCode(phone);

        assertThat(confirmReset(first, firstCode, NEW_PASSWORD).status()).isEqualTo(204);
        var reused = confirmReset(first, firstCode, "yet another passphrase");
        assertThat(reused.status()).isEqualTo(422);
        assertThat(code(reused)).isEqualTo("OTP_INVALID");

        clock.advance(Duration.ofMinutes(1));
        String second = requestReset(phone).json().get("challengeId").asText();
        String secondCode = sentCode(phone);
        clock.advance(Duration.ofMinutes(5).plusSeconds(1));
        var expired = confirmReset(second, secondCode, "yet another passphrase");
        assertThat(expired.status()).isEqualTo(422);
        assertThat(code(expired)).isEqualTo("OTP_EXPIRED");
    }

    @Test
    void aResetCodeCannotVerifyAContactAndARegistrationCodeCannotResetAPassword() {
        String phone = activeAccount();
        clock.advance(Duration.ofMinutes(1));
        String reset = requestReset(phone).json().get("challengeId").asText();

        var asVerification = api.post("/auth/verifications/" + reset + "/confirm",
                "{\"code\":\"" + sentCode(phone) + "\"}");

        assertThat(asVerification.status()).isEqualTo(422);
        assertThat(code(asVerification)).isEqualTo("OTP_INVALID");
        // The reset code is still good for its own purpose.
        assertThat(confirmReset(reset, sentCode(phone), NEW_PASSWORD).status()).isEqualTo(204);
    }

    @Test
    @Tag("THR-12")
    void aResetClearsTheSignInLockout() {
        String phone = activeAccount();
        for (int i = 0; i < 5; i++) {
            api.post("/auth/login", login(phone, "wrong " + i));
        }
        // A failure after the first lock locks again, for 2 minutes; by then the registration code's cooldown is over.
        clock.advance(Duration.ofMinutes(1));
        api.post("/auth/login", login(phone, "wrong again"));
        assertThat(code(api.post("/auth/login", login(phone, PASSWORD)))).isEqualTo("ACCOUNT_LOCKED");

        String challenge = requestReset(phone).json().get("challengeId").asText();
        assertThat(confirmReset(challenge, sentCode(phone), NEW_PASSWORD).status()).isEqualTo(204);

        assertThat(api.post("/auth/login", login(phone, NEW_PASSWORD)).status()).isEqualTo(200);
    }

    @Test
    void aTooShortNewPasswordIsRejectedByTheContract() {
        var answer = api.post("/auth/password-resets/confirm", """
                {"challengeId":"019b1d6e-0000-7000-8000-000000000000","code":"123456","newPassword":"short"}
                """.strip()).conformsTo("confirmPasswordReset");

        assertThat(answer.status()).isEqualTo(400);
        assertThat(code(answer)).isEqualTo("VALIDATION_FAILED");
    }
}
