package vn.phsms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.support.Fixtures.PASSWORD;
import static vn.phsms.support.Fixtures.freshPhone;
import static vn.phsms.support.Fixtures.login;
import static vn.phsms.support.Fixtures.registration;

import java.time.Duration;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jwt.SignedJWT;

import vn.phsms.support.ApiIT;

/** FR-AUTH-003 Sign in with credentials. */
@Tag("FR-AUTH-003")
class SignInIT extends ApiIT {

    static final String REFRESH_COOKIE = "__Secure-phsms_rt";

    @Test
    void tc_api_040_validCredentialsGiveFiveMinuteEs256TokenAndRefreshCookie() throws Exception {
        String phone = activeAccount();

        var response = api.post("/auth/login", login(phone, PASSWORD)).conformsTo("login");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.json().get("tokenType").asText()).isEqualTo("Bearer");
        assertThat(response.json().get("expiresIn").asInt()).isEqualTo(300);
        assertThat(response.json().get("context").get("type").asText()).isEqualTo("OWNER");

        SignedJWT jwt = SignedJWT.parse(response.json().get("accessToken").asText());
        assertThat(jwt.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.ES256);
        assertThat(jwt.getHeader().getKeyID()).isEqualTo(SIGNING_KEY.getKeyID());
        assertThat(jwt.verify(new ECDSAVerifier(SIGNING_KEY.toPublicJWK()))).isTrue();
        var claims = jwt.getJWTClaimsSet();
        assertThat(claims.getExpirationTime().toInstant()).isEqualTo(clock.instant().plusSeconds(300));
        assertThat(claims.getSubject()).isNotBlank();
        assertThat(claims.getStringClaim("sid")).isNotBlank();

        String cookie = response.setCookie(REFRESH_COOKIE);
        assertThat(cookie).contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/v1/auth");
        String refreshToken = response.cookieValue(REFRESH_COOKIE);
        assertThat(refreshToken).hasSizeGreaterThanOrEqualTo(43);
        assertThat(response.body()).doesNotContain(refreshToken);
    }

    @Test
    void at_fr_auth_003_ac1_signInCreatesSessionAndIsAudited() throws Exception {
        String phone = activeAccount();

        String token = api.post("/auth/login", login(phone, PASSWORD)).json().get("accessToken").asText();

        String userId = SignedJWT.parse(token).getJWTClaimsSet().getSubject();
        assertThat(auditActions(userId)).containsSubsequence("CONTACT_VERIFIED", "LOGIN_SUCCESS");
    }

    @Test
    void at_fr_auth_003_ac3_unknownUserAndWrongPasswordLookTheSame() {
        String phone = activeAccount();

        var wrongPassword = api.post("/auth/login", login(phone, "not the password")).conformsTo("login");
        var unknownUser = api.post("/auth/login", login(freshPhone(), PASSWORD)).conformsTo("login");
        var unverified = api.post("/auth/login", login(pendingAccount(), PASSWORD)).conformsTo("login");

        for (var response : new vn.phsms.support.Api.Response[] {wrongPassword, unknownUser, unverified}) {
            assertThat(response.status()).isEqualTo(401);
            assertThat(response.json().get("code").asText()).isEqualTo("INVALID_CREDENTIALS");
            assertThat(response.setCookie(REFRESH_COOKIE)).isNull();
        }
        assertThat(unknownUser.json().get("title")).isEqualTo(wrongPassword.json().get("title"));
        assertThat(unknownUser.json().get("detail")).isEqualTo(wrongPassword.json().get("detail"));
    }

    @Test
    void at_fr_auth_003_ac3_unknownUserTakesAboutAsLongAsWrongPassword() {
        String phone = activeAccount();
        api.post("/auth/login", login(phone, "warm-up")); // first Argon2 call pays class loading

        long wrong = median(() -> api.post("/auth/login", login(phone, "not the password")));
        long unknown = median(() -> api.post("/auth/login", login(freshPhone(), "not the password")));

        // Both paths run one Argon2id verification; without it the unknown path is ~100x faster.
        assertThat((double) unknown).isGreaterThan(wrong * 0.5);
    }

    @Test
    @Tag("THR-12")
    void tc_sec_051_at_fr_auth_003_ac2_fiveFailuresLockTheAccountWithBackOff() throws Exception {
        String phone = activeAccount();
        for (int i = 0; i < 5; i++) {
            assertThat(api.post("/auth/login", login(phone, "wrong " + i)).json().get("code").asText())
                    .isEqualTo("INVALID_CREDENTIALS");
        }

        var locked = api.post("/auth/login", login(phone, PASSWORD)).conformsTo("login");
        assertThat(locked.status()).isEqualTo(401);
        assertThat(locked.json().get("code").asText()).isEqualTo("ACCOUNT_LOCKED");
        assertThat(locked.header("Retry-After")).isEqualTo("60");
        assertThat(messages.lastSentTo(phone).orElseThrow().template()).isEqualTo("ACCOUNT_LOCKED");

        // A further failure after the first lock ends locks again for twice as long (1, 2, 4 … 60 min).
        clock.advance(Duration.ofMinutes(1));
        api.post("/auth/login", login(phone, "wrong again"));
        var relocked = api.post("/auth/login", login(phone, PASSWORD));
        assertThat(relocked.json().get("code").asText()).isEqualTo("ACCOUNT_LOCKED");
        assertThat(relocked.header("Retry-After")).isEqualTo("120");
        // One notice per lock streak: repeated relocks must not become an SMS pump (THR-12).
        assertThat(messages.countSentTo(phone)).isEqualTo(2);

        clock.advance(Duration.ofMinutes(2));
        var token = api.post("/auth/login", login(phone, PASSWORD));
        assertThat(token.status()).isEqualTo(200);
        String userId = SignedJWT.parse(token.json().get("accessToken").asText()).getJWTClaimsSet().getSubject();
        assertThat(auditActions(userId)).contains("ACCOUNT_LOCKED");

        // The success cleared the counter: a single new failure does not lock.
        api.post("/auth/login", login(phone, "wrong after success"));
        assertThat(api.post("/auth/login", login(phone, PASSWORD)).status()).isEqualTo(200);
    }

    @Test
    @Tag("THR-12")
    void tc_sec_051_unknownIdentifierLocksLikeARealAccount() {
        // Otherwise the sixth answer (ACCOUNT_LOCKED or not) would tell whether the account exists (AC3).
        String unknown = freshPhone();
        for (int i = 0; i < 5; i++) {
            assertThat(api.post("/auth/login", login(unknown, "wrong " + i)).json().get("code").asText())
                    .isEqualTo("INVALID_CREDENTIALS");
        }

        var sixth = api.post("/auth/login", login(unknown, PASSWORD)).conformsTo("login");

        assertThat(sixth.status()).isEqualTo(401);
        assertThat(sixth.json().get("code").asText()).isEqualTo("ACCOUNT_LOCKED");
        assertThat(sixth.header("Retry-After")).isEqualTo("60");
    }

    @Test
    @Tag("THR-12")
    void tc_sec_051_successBeforeTheFifthFailureResetsTheCounter() {
        String phone = activeAccount();
        for (int i = 0; i < 4; i++) {
            api.post("/auth/login", login(phone, "wrong " + i));
        }
        assertThat(api.post("/auth/login", login(phone, PASSWORD)).status()).isEqualTo(200);
        for (int i = 0; i < 4; i++) {
            api.post("/auth/login", login(phone, "wrong " + i));
        }

        assertThat(api.post("/auth/login", login(phone, PASSWORD)).status()).isEqualTo(200);
    }

    private String pendingAccount() {
        String phone = freshPhone();
        api.post("/auth/register", registration(phone));
        return phone;
    }

    private static long median(Runnable call) {
        long[] samples = new long[3];
        for (int i = 0; i < samples.length; i++) {
            long start = System.nanoTime();
            call.run();
            samples[i] = System.nanoTime() - start;
        }
        java.util.Arrays.sort(samples);
        return samples[1];
    }

    /** Audit actions about or by a user, in order. */
    static java.util.List<String> auditActions(String userId) throws Exception {
        try (var c = connectAsOwner(); var st = c.prepareStatement("""
                select action from audit.audit_event where target_id = ?::uuid or actor_user_id = ?::uuid order by seq
                """)) {
            st.setString(1, userId);
            st.setString(2, userId);
            var rs = st.executeQuery();
            var actions = new java.util.ArrayList<String>();
            while (rs.next()) {
                actions.add(rs.getString(1));
            }
            return actions;
        }
    }
}
