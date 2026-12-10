package vn.phsms.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.support.Fixtures.PASSWORD;
import static vn.phsms.support.Fixtures.login;

import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;

import vn.phsms.support.Api;
import vn.phsms.support.ApiIT;

/** Bearer access tokens on protected endpoints (SDS 06 §2.2, NFR-SEC-12). */
@Tag("NFR-SEC-12")
class AccessTokenIT extends ApiIT {

    /** Any bearer-protected operation; /me/contexts itself is built in PHS-05. */
    private static final String PROTECTED = "/me/contexts";

    private Api.Response call(String token) {
        return api.send("GET", PROTECTED, null, token == null ? Map.of() : Map.of("Authorization", "Bearer " + token));
    }

    private String signIn() {
        return api.post("/auth/login", login(activeAccount(), PASSWORD)).json().get("accessToken").asText();
    }

    private static void assertUnauthenticated(Api.Response response, String code) {
        response.isProblem();
        assertThat(response.status()).isEqualTo(401);
        assertThat(response.json().get("code").asText()).isEqualTo(code);
    }

    @Test
    void validTokenPassesAuthentication() {
        var response = call(signIn());
        assertThat(response.status()).isNotIn(401, 403);
    }

    @Test
    void missingTokenIsRejected() {
        assertUnauthenticated(call(null).conformsTo("listMyContexts"), "TOKEN_INVALID");
    }

    @Test
    void tc_api_042_tokenExpiresAfterFiveMinutes() {
        String token = signIn();
        clock.advance(Duration.ofMinutes(5).minusSeconds(1));
        assertThat(call(token).status()).isNotIn(401, 403);

        clock.advance(Duration.ofSeconds(1));
        assertUnauthenticated(call(token).conformsTo("listMyContexts"), "TOKEN_EXPIRED");
    }

    @Test
    @Tag("TC-SEC-059")
    void tc_sec_059_forgedOrForeignTokensAreInvalid() throws Exception {
        JWTClaimsSet valid = SignedJWT.parse(signIn()).getJWTClaimsSet();

        String none = new PlainJWT(valid).serialize();
        String hmacWithPublicKey = sign(new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), valid),
                new MACSigner(SIGNING_KEY.toECPublicKey().getEncoded()));
        String wrongIssuer = es256(new JWTClaimsSet.Builder(valid).issuer("https://evil.example").build());
        String wrongAudience = es256(new JWTClaimsSet.Builder(valid).audience(List.of("other-api")).build());
        String noExpiry = es256(new JWTClaimsSet.Builder(valid).expirationTime(null).build());
        String[] parts = es256(valid).split("\\.");
        String tampered = parts[0] + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(
                new JWTClaimsSet.Builder(valid).subject("00000000-0000-7000-8000-000000000000").build()
                        .toString().getBytes()) + "." + parts[2];

        for (String token : List.of(none, hmacWithPublicKey, wrongIssuer, wrongAudience, noExpiry, tampered, "abc")) {
            assertUnauthenticated(call(token), "TOKEN_INVALID");
        }
    }

    @Test
    @Tag("TC-SEC-059")
    void tc_sec_059_expiredForgedTokenIsInvalidNotExpired() throws Exception {
        JWTClaimsSet valid = SignedJWT.parse(signIn()).getJWTClaimsSet();
        String expiredWrongIssuer = es256(new JWTClaimsSet.Builder(valid).issuer("https://evil.example")
                .expirationTime(new Date(clock.millis() - 1000)).build());

        assertUnauthenticated(call(expiredWrongIssuer), "TOKEN_INVALID");
    }

    private static String es256(JWTClaimsSet claims) throws Exception {
        return sign(new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(SIGNING_KEY.getKeyID()).build(), claims),
                new ECDSASigner(SIGNING_KEY));
    }

    private static String sign(SignedJWT jwt, com.nimbusds.jose.JWSSigner signer) throws Exception {
        jwt.sign(signer);
        return jwt.serialize();
    }
}
