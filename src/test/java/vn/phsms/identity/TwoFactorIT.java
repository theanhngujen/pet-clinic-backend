package vn.phsms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.support.Fixtures.PASSWORD;
import static vn.phsms.support.Fixtures.login;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.nimbusds.jwt.SignedJWT;

import vn.phsms.support.Api;
import vn.phsms.support.ApiIT;
import vn.phsms.support.TotpCodes;

/** FR-AUTH-006 Two-factor authentication and the BR-SEC-010 step-up. */
@Tag("FR-AUTH-006")
class TwoFactorIT extends ApiIT {

    private static final String COOKIE = "__Secure-phsms_rt";
    /** The enrolment request with the account password. */
    private static final String ENROL = "{\"password\":\"" + PASSWORD + "\"}";

    /** An account with confirmed TOTP: its phone, secret and recovery codes. */
    private record Enrolled(String phone, String secret, List<String> recoveryCodes, Map<String, String> bearer,
                            String refreshToken) {
    }

    /** Enrols and confirms TOTP, then moves the clock to the next step: the confirming code is used up. */
    private Enrolled enrolled() {
        String phone = activeAccount();
        var signedIn = signIn(phone);
        Map<String, String> bearer = bearer(signedIn);
        var enrolment = api.send("POST", "/me/2fa/totp", ENROL, bearer).conformsTo("enrolTotp");
        assertThat(enrolment.status()).isEqualTo(201);
        String secret = enrolment.json().get("secret").asText();
        var confirmed = api.send("POST", "/me/2fa/totp/confirm", codeBody(TotpCodes.at(secret, clock.instant())), bearer)
                .conformsTo("confirmTotp");
        assertThat(confirmed.status()).isEqualTo(200);
        List<String> codes = new ArrayList<>();
        confirmed.json().get("recoveryCodes").forEach(c -> codes.add(c.asText()));
        clock.advance(Duration.ofSeconds(30));
        return new Enrolled(phone, secret, codes, bearer, signedIn.cookieValue(COOKIE));
    }

    private static String codeBody(String code) {
        return "{\"code\":\"" + code + "\"}";
    }

    private String totpNow(Enrolled account) {
        return TotpCodes.at(account.secret(), clock.instant());
    }

    private Api.Response secondFactor(String challengeId, String method, String code) {
        return api.post("/auth/login/2fa", """
                {"challengeId":"%s","method":"%s","code":"%s"}
                """.formatted(challengeId, method, code).strip());
    }

    private Api.Response stepUp(Map<String, String> bearer, String method, String password, String code) {
        return api.send("POST", "/auth/step-up", """
                {"method":"%s","secret":"%s","code":"%s"}
                """.formatted(method, password, code).strip(), bearer);
    }

    private static String code(Api.Response problem) {
        return problem.json().get("code").asText();
    }

    @Test
    void tc_api_041_withTotpSignInAnswers202WithoutTokensThenTheCodeGivesTokens() throws Exception {
        Enrolled account = enrolled();

        var first = api.post("/auth/login", login(account.phone(), PASSWORD)).conformsTo("login");

        assertThat(first.status()).isEqualTo(202);
        assertThat(first.json().has("accessToken")).isFalse();
        assertThat(first.setCookie(COOKIE)).isNull();
        assertThat(first.json().get("methods").toString()).isEqualTo("[\"TOTP\",\"RECOVERY_CODE\"]");
        String challengeId = first.json().get("challengeId").asText();

        var second = secondFactor(challengeId, "TOTP", totpNow(account)).conformsTo("completeTwoFactor");

        assertThat(second.status()).isEqualTo(200);
        assertThat(second.setCookie(COOKIE)).contains("HttpOnly", "SameSite=Strict");
        var claims = SignedJWT.parse(second.json().get("accessToken").asText()).getJWTClaimsSet();
        assertThat(claims.getStringListClaim("amr")).containsExactly("pwd", "otp");
        assertThat(SignInIT.auditActions(claims.getSubject()))
                .containsSubsequence("TWO_FACTOR_ENABLED", "LOGIN_SECOND_FACTOR_REQUIRED", "LOGIN_SUCCESS");
        // The challenge is used up.
        clock.advance(Duration.ofSeconds(30));
        assertThat(secondFactor(challengeId, "TOTP", totpNow(account)).status()).isEqualTo(401);
    }

    @Test
    void tc_api_041_aWrongCodeIsRefusedAndFiveWrongCodesEndTheChallenge() {
        Enrolled account = enrolled();
        String challengeId = signIn(account.phone()).json().get("challengeId").asText();
        String right = totpNow(account);
        String wrong = right.equals("000000") ? "111111" : "000000";

        var refused = secondFactor(challengeId, "TOTP", wrong).conformsTo("completeTwoFactor");
        assertThat(refused.status()).isEqualTo(401);
        assertThat(code(refused)).isEqualTo("INVALID_CREDENTIALS");
        for (int i = 0; i < 4; i++) {
            secondFactor(challengeId, "TOTP", wrong);
        }

        assertThat(secondFactor(challengeId, "TOTP", right).status()).isEqualTo(401);
        // The five failures also locked the account for a minute; after it, a new sign-in starts a new challenge.
        clock.advance(Duration.ofMinutes(1));
        String fresh = signIn(account.phone()).json().get("challengeId").asText();
        assertThat(secondFactor(fresh, "TOTP", totpNow(account)).status()).isEqualTo(200);
    }

    @Test
    @Tag("THR-12")
    void wrongCodesLockTheAccountEvenAcrossNewSignIns() {
        Enrolled account = enrolled();
        String wrong = totpNow(account).equals("000000") ? "111111" : "000000";

        // A right password must not clear the failures of the second step, or new sign-ins would allow endless guesses.
        for (int i = 0; i < 5; i++) {
            String challengeId = signIn(account.phone()).json().get("challengeId").asText();
            assertThat(code(secondFactor(challengeId, "TOTP", wrong))).isEqualTo("INVALID_CREDENTIALS");
        }

        var locked = api.post("/auth/login", login(account.phone(), PASSWORD)).conformsTo("login");
        assertThat(locked.status()).isEqualTo(401);
        assertThat(code(locked)).isEqualTo("ACCOUNT_LOCKED");
        assertThat(messages.lastSentTo(account.phone()).orElseThrow().template()).isEqualTo("ACCOUNT_LOCKED");
    }

    @Test
    @Tag("THR-12")
    void theSecondStepIsRefusedWhenTheAccountWasLockedMeanwhile() {
        Enrolled account = enrolled();
        String challengeId = signIn(account.phone()).json().get("challengeId").asText();
        for (int i = 0; i < 5; i++) {
            api.post("/auth/login", login(account.phone(), "wrong " + i));
        }

        var refused = secondFactor(challengeId, "TOTP", totpNow(account)).conformsTo("completeTwoFactor");

        assertThat(refused.status()).isEqualTo(401);
        assertThat(code(refused)).isEqualTo("ACCOUNT_LOCKED");
    }

    @Test
    void theSecondStepIsRefusedWhenTheAccountWasClosedMeanwhile() throws Exception {
        Enrolled account = enrolled();
        String challengeId = signIn(account.phone()).json().get("challengeId").asText();
        try (var c = connectAsOwner(); var st = c.prepareStatement("""
                update iam.user_account set status = 'CLOSED'
                where id = (select user_id from iam.user_contact where type = 'PHONE' and value = ?)
                """)) {
            st.setString(1, account.phone());
            st.execute();
        }

        var refused = secondFactor(challengeId, "TOTP", totpNow(account));

        assertThat(refused.status()).isEqualTo(401);
        assertThat(code(refused)).isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    void aTotpCodeIsAcceptedOnlyOnce() {
        Enrolled account = enrolled();
        String code = totpNow(account);

        assertThat(secondFactor(signIn(account.phone()).json().get("challengeId").asText(), "TOTP", code).status())
                .isEqualTo(200);
        assertThat(secondFactor(signIn(account.phone()).json().get("challengeId").asText(), "TOTP", code).status())
                .isEqualTo(401);
    }

    @Test
    void anExpiredChallengeNeedsANewSignIn() {
        Enrolled account = enrolled();
        String challengeId = signIn(account.phone()).json().get("challengeId").asText();

        clock.advance(Duration.ofMinutes(5));

        assertThat(secondFactor(challengeId, "TOTP", totpNow(account)).status()).isEqualTo(401);
    }

    @Test
    void tc_sec_055_aRecoveryCodeSignsInOnce() {
        Enrolled account = enrolled();
        assertThat(account.recoveryCodes()).hasSize(10).doesNotHaveDuplicates();
        String recoveryCode = account.recoveryCodes().get(4);

        var first = secondFactor(signIn(account.phone()).json().get("challengeId").asText(), "RECOVERY_CODE",
                recoveryCode.toUpperCase());
        var second = secondFactor(signIn(account.phone()).json().get("challengeId").asText(), "RECOVERY_CODE",
                recoveryCode);

        assertThat(first.status()).isEqualTo(200);
        assertThat(second.status()).isEqualTo(401);
        assertThat(code(second)).isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    @Tag("NFR-SEC-05")
    void tc_sec_072_theTotpSecretIsStoredEncryptedAndNeverReturnedAgain() throws Exception {
        Enrolled account = enrolled();
        String userId;
        var signedIn = secondFactor(signIn(account.phone()).json().get("challengeId").asText(), "TOTP",
                totpNow(account));
        userId = SignedJWT.parse(signedIn.json().get("accessToken").asText()).getJWTClaimsSet().getSubject();

        try (var c = connectAsOwner(); var st = c.prepareStatement("""
                select pg_typeof(secret_enc)::text, secret_enc, key_id, recovery_codes_hash
                from iam.totp_secret where user_id = ?::uuid
                """)) {
            st.setString(1, userId);
            var rs = st.executeQuery();
            assertThat(rs.next()).isTrue();
            assertThat(rs.getString(1)).isEqualTo("bytea");
            byte[] stored = rs.getBytes(2);
            assertThat(new String(stored, java.nio.charset.StandardCharsets.ISO_8859_1)).doesNotContain(account.secret());
            assertThat(stored.length).isGreaterThan(60);
            assertThat(rs.getString(3)).isEqualTo("test-k2");
            String hashes = String.join(",", (String[]) rs.getArray(4).getArray());
            account.recoveryCodes().forEach(rc -> assertThat(hashes).doesNotContain(rc));
        }
        // Not in later answers: a new enrolment is refused instead of showing the secret again.
        var again = api.send("POST", "/me/2fa/totp", ENROL, bearer(signedIn)).conformsTo("enrolTotp");
        assertThat(again.status()).isEqualTo(409);
        assertThat(code(again)).isEqualTo("INVALID_STATE_TRANSITION");
        assertThat(again.body()).doesNotContain(account.secret());
        assertThat(signedIn.body()).doesNotContain(account.secret());
    }

    @Test
    void confirmingWithAWrongCodeOrWithoutAPendingEnrolmentIsRefused() {
        String phone = activeAccount();
        Map<String, String> bearer = bearer(signIn(phone));

        var nothingPending = api.send("POST", "/me/2fa/totp/confirm", codeBody("123456"), bearer)
                .conformsTo("confirmTotp");
        assertThat(nothingPending.status()).isEqualTo(409);

        String secret = api.send("POST", "/me/2fa/totp", ENROL, bearer).json().get("secret").asText();
        String right = TotpCodes.at(secret, clock.instant());
        var wrong = api.send("POST", "/me/2fa/totp/confirm", codeBody(right.equals("000000") ? "111111" : "000000"),
                bearer).conformsTo("confirmTotp");
        assertThat(wrong.status()).isEqualTo(422);
        assertThat(code(wrong)).isEqualTo("OTP_INVALID");
        // Until confirmed, sign-in does not ask for the second factor.
        assertThat(signIn(phone).status()).isEqualTo(200);
    }

    @Test
    void theOtpauthUriCarriesTheSecretAndTheAppSettings() {
        Map<String, String> bearer = bearer(signIn(activeAccount()));

        JsonNode enrolment = api.send("POST", "/me/2fa/totp", ENROL, bearer).json();

        String secret = enrolment.get("secret").asText();
        assertThat(secret).matches("[A-Z2-7]{32}");
        assertThat(enrolment.get("otpauthUri").asText()).isEqualTo("otpauth://totp/PHSMS?secret=" + secret
                + "&issuer=PHSMS&algorithm=SHA1&digits=6&period=30");
    }

    @Test
    @Tag("THR-12")
    void enrolmentNeedsThePasswordSoATokenAloneCannotPlantASecondFactor() {
        String phone = activeAccount();
        Map<String, String> bearer = bearer(signIn(phone));

        var missing = api.send("POST", "/me/2fa/totp", null, bearer).conformsTo("enrolTotp");
        var wrong = api.send("POST", "/me/2fa/totp", "{\"password\":\"not the password\"}", bearer)
                .conformsTo("enrolTotp");

        assertThat(missing.status()).isEqualTo(400);
        assertThat(wrong.status()).isEqualTo(401);
        assertThat(code(wrong)).isEqualTo("INVALID_CREDENTIALS");
        for (int i = 0; i < 4; i++) {
            api.send("POST", "/me/2fa/totp", "{\"password\":\"wrong " + i + "\"}", bearer);
        }
        var locked = api.send("POST", "/me/2fa/totp", ENROL, bearer).conformsTo("enrolTotp");
        assertThat(locked.status()).isEqualTo(401);
        assertThat(code(locked)).isEqualTo("ACCOUNT_LOCKED");
    }

    @Test
    @Tag("FR-AUTH-005")
    void aPasswordResetRemovesTotpAndTellsTheUser() {
        Enrolled account = enrolled();
        // The OTP cooldown of the registration code applies to the same phone.
        clock.advance(Duration.ofMinutes(1));
        String challengeId = api.post("/auth/password-resets", "{\"identifier\":\"" + account.phone() + "\"}")
                .json().get("challengeId").asText();
        String newPassword = "a brand new passphrase";
        assertThat(api.post("/auth/password-resets/confirm", """
                {"challengeId":"%s","code":"%s","newPassword":"%s"}
                """.formatted(challengeId, sentCode(account.phone()), newPassword).strip()).status())
                .isEqualTo(204);

        var notice = messages.lastSentTo(account.phone()).orElseThrow();
        assertThat(notice.template()).isEqualTo("PASSWORD_CHANGED");
        assertThat(notice.params()).containsEntry("twoFactorRemoved", "true");
        // The planted or lost authenticator no longer stands between the owner and the account.
        var signedIn = api.post("/auth/login", login(account.phone(), newPassword));
        assertThat(signedIn.status()).isEqualTo(200);
        assertThat(stepUp(bearer(signedIn), "PASSWORD_AND_TOTP", newPassword, totpNow(account)).status())
                .isEqualTo(403);
    }

    @Test
    @Tag("BR-SEC-010")
    void stepUpNeedsAnEnrolledSecondFactor() {
        Map<String, String> bearer = bearer(signIn(activeAccount()));

        var answer = stepUp(bearer, "PASSWORD_AND_TOTP", PASSWORD, "123456").conformsTo("stepUp");

        assertThat(answer.status()).isEqualTo(403);
        assertThat(code(answer)).isEqualTo("TWO_FACTOR_ENROLMENT_REQUIRED");
        assertThat(answer.json().get("ruleId").asText()).isEqualTo("BR-SEC-010");
    }

    @Test
    @Tag("BR-SEC-010")
    void disablingTotpNeedsARecentStepUp() throws Exception {
        Enrolled account = enrolled();

        var withoutStepUp = api.send("POST", "/me/2fa/totp/disable", null, account.bearer()).conformsTo("disableTotp");
        assertThat(withoutStepUp.status()).isEqualTo(403);
        assertThat(code(withoutStepUp)).isEqualTo("STEP_UP_REQUIRED");

        var steppedUp = stepUp(account.bearer(), "PASSWORD_AND_TOTP", PASSWORD, totpNow(account)).conformsTo("stepUp");
        assertThat(steppedUp.status()).isEqualTo(200);
        assertThat(Instant.parse(steppedUp.json().get("stepUpUntil").asText()))
                .isEqualTo(clock.instant().plus(Duration.ofMinutes(5)));
        String userId = SignedJWT.parse(steppedUp.json().get("accessToken").asText()).getJWTClaimsSet().getSubject();

        // The step-up belongs to the session, so the earlier access token benefits from it too.
        clock.advance(Duration.ofMinutes(4));
        var disabled = api.send("POST", "/me/2fa/totp/disable", null, account.bearer()).conformsTo("disableTotp");
        assertThat(disabled.status()).isEqualTo(204);
        assertThat(signIn(account.phone()).status()).isEqualTo(200);
        assertThat(SignInIT.auditActions(userId)).containsSubsequence("STEP_UP", "TWO_FACTOR_DISABLED");
    }

    @Test
    @Tag("BR-SEC-010")
    void aStepUpCountsForFiveMinutesOnly() {
        Enrolled account = enrolled();
        var steppedUp = stepUp(account.bearer(), "PASSWORD_AND_RECOVERY_CODE", PASSWORD,
                account.recoveryCodes().getFirst());
        assertThat(steppedUp.status()).isEqualTo(200);

        clock.advance(Duration.ofMinutes(5));
        // A refreshed access token of the same session: the step-up is not renewed by refreshing.
        var refreshed = api.send("POST", "/auth/refresh", null, Map.of("Cookie", COOKIE + "=" + account.refreshToken(),
                "X-PHSMS-CSRF", "1", "Origin", FRONTEND_ORIGIN));
        assertThat(refreshed.status()).isEqualTo(200);

        var answer = api.send("POST", "/me/2fa/totp/disable", null, bearer(refreshed)).conformsTo("disableTotp");
        assertThat(answer.status()).isEqualTo(403);
        assertThat(code(answer)).isEqualTo("STEP_UP_REQUIRED");
    }

    @Test
    @Tag("BR-SEC-010")
    void aWrongPasswordOrCodeAtStepUpIsRefusedAndTheFailuresLockLikeSignIn() {
        Enrolled account = enrolled();

        var wrongCode = stepUp(account.bearer(), "PASSWORD_AND_TOTP", PASSWORD,
                totpNow(account).equals("000000") ? "111111" : "000000").conformsTo("stepUp");
        assertThat(wrongCode.status()).isEqualTo(401);
        assertThat(code(wrongCode)).isEqualTo("INVALID_CREDENTIALS");

        // The wrong code was the first failure; four wrong passwords make five and lock.
        for (int i = 0; i < 4; i++) {
            assertThat(code(stepUp(account.bearer(), "PASSWORD_AND_TOTP", "wrong " + i, totpNow(account))))
                    .isEqualTo("INVALID_CREDENTIALS");
        }
        var locked = stepUp(account.bearer(), "PASSWORD_AND_TOTP", PASSWORD, totpNow(account)).conformsTo("stepUp");
        assertThat(locked.status()).isEqualTo(401);
        assertThat(code(locked)).isEqualTo("ACCOUNT_LOCKED");
        assertThat(code(api.post("/auth/login", login(account.phone(), PASSWORD)))).isEqualTo("ACCOUNT_LOCKED");
    }

    @Test
    @Tag("BR-SEC-010")
    void wrongCodesWithTheRightPasswordAtStepUpLockToo() {
        Enrolled account = enrolled();
        String wrong = totpNow(account).equals("000000") ? "111111" : "000000";

        for (int i = 0; i < 5; i++) {
            assertThat(code(stepUp(account.bearer(), "PASSWORD_AND_TOTP", PASSWORD, wrong)))
                    .isEqualTo("INVALID_CREDENTIALS");
        }

        assertThat(code(stepUp(account.bearer(), "PASSWORD_AND_TOTP", PASSWORD, totpNow(account))))
                .isEqualTo("ACCOUNT_LOCKED");
    }

    @Test
    @Tag("BR-SEC-010")
    void smsOrEmailCodesAreNotOfferedYet() {
        Enrolled account = enrolled();

        var stepUp = stepUp(account.bearer(), "PASSWORD_AND_OTP", PASSWORD, "123456");
        var signIn = secondFactor(signIn(account.phone()).json().get("challengeId").asText(), "SMS_OTP", "123456");

        assertThat(stepUp.status()).isEqualTo(403);
        assertThat(code(stepUp)).isEqualTo("TWO_FACTOR_ENROLMENT_REQUIRED");
        assertThat(signIn.status()).isEqualTo(401);
    }

    @Test
    void stepUpAndSecondFactorAreRateLimitedPerAddress() {
        Map<String, String> bearer = bearer(signIn(activeAccount()));
        Api.Response last = null;
        for (int i = 0; i < 11; i++) {
            last = stepUp(bearer, "PASSWORD_AND_TOTP", PASSWORD, "123456");
        }
        assertThat(last.status()).isEqualTo(429);
        assertThat(last.header("RateLimit-Limit")).isEqualTo("10");
        // Each operation has its own window: sign-in from the same address still works.
        assertThat(signIn(activeAccount()).status()).isEqualTo(200);
        // TOTP enrolment takes the password too, so it is limited the same way.
        Api.Response enrolment = null;
        for (int i = 0; i < 11; i++) {
            enrolment = api.send("POST", "/me/2fa/totp", ENROL, bearer);
        }
        assertThat(enrolment.status()).isEqualTo(429);
    }
}
