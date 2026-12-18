package vn.phsms.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Duration;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;
import vn.phsms.support.ProbeController;

class RejectUnauthorizedRequestsTest extends ApiTest {

    private static final String CURRENT_STAFF_MEMBER = "/api/v1/staff/me";

    @Test
    void request_without_access_token_is_rejected_as_unauthenticated() {
        // given
        var anonymous = api;

        // when
        var response = anonymous.get().uri(CURRENT_STAFF_MEMBER).exchange();

        // then
        expectUnauthenticated(response);
    }

    @Test
    void access_token_signed_with_another_key_is_rejected_as_unauthenticated() throws JOSEException {
        // given
        var forged = signedIn(tokenSignedWithAnotherKey());

        // when
        var response = forged.get().uri(CURRENT_STAFF_MEMBER).exchange();

        // then
        expectUnauthenticated(response);
    }

    @Test
    void access_token_is_rejected_as_unauthenticated_once_its_15_minutes_have_passed() {
        // given
        var admin = asFirstAdmin();
        clock.advance(Duration.ofMinutes(15).plusSeconds(1));

        // when
        var response = admin.get().uri(CURRENT_STAFF_MEMBER).exchange();

        // then
        expectUnauthenticated(response);
    }

    @Test
    void access_token_still_works_shortly_before_it_expires() {
        // given
        var admin = asFirstAdmin();
        clock.advance(Duration.ofMinutes(15).minusSeconds(1));

        // when
        var response = admin.get().uri(CURRENT_STAFF_MEMBER).exchange();

        // then
        response.expectStatus().isOk();
    }

    @Test
    void staff_member_without_the_required_role_is_denied_access() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = admin.get().uri(ProbeController.CUSTOMERS_ONLY_PATH).exchange();

        // then
        response.expectStatus()
                .isForbidden()
                .expectHeader()
                .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo(403)
                .jsonPath("$.code")
                .isEqualTo("access-denied")
                .jsonPath("$.instance")
                .isEqualTo(ProbeController.CUSTOMERS_ONLY_PATH);
    }

    private static void expectUnauthenticated(ResponseSpec response) {
        response.expectStatus()
                .isUnauthorized()
                .expectHeader()
                .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectHeader()
                .value(HttpHeaders.WWW_AUTHENTICATE, value -> assertThat(value).startsWith("Bearer"))
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo(401)
                .jsonPath("$.code")
                .isEqualTo("unauthenticated")
                .jsonPath("$.instance")
                .isEqualTo(CURRENT_STAFF_MEMBER);
    }

    /** A token our API would accept in every respect except that another key signed it. */
    private String tokenSignedWithAnotherKey() throws JOSEException {
        var otherKey = new ECKeyGenerator(Curve.P_256).keyID("test").generate();
        var now = clock.instant();
        var claims = new JWTClaimsSet.Builder()
                .issuer("phsms")
                .subject(UUID.randomUUID().toString())
                .claim("role", "ADMIN")
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(Duration.ofMinutes(15))))
                .build();
        var token = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.ES256).keyID("test").build(), claims);
        token.sign(new ECDSASigner(otherKey));
        return token.serialize();
    }
}
