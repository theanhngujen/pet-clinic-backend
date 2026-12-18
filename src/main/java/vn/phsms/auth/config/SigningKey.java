package vn.phsms.auth.config;

import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import java.text.ParseException;

/** The ES256 access-token signing key: a private P-256 JWK from {@code phsms.security.jwt-signing-jwk}. */
record SigningKey(ECKey jwk) {

    // The parse error is dropped on purpose: its message could echo key material.
    @SuppressWarnings("PMD.PreserveStackTrace")
    static SigningKey parse(String json) {
        JWK parsed;
        try {
            parsed = JWK.parse(json);
        } catch (ParseException e) {
            throw new IllegalStateException("phsms.security.jwt-signing-jwk is not a valid JWK");
        }
        if (!(parsed instanceof ECKey key) || !Curve.P_256.equals(key.getCurve()) || !key.isPrivate()) {
            throw new IllegalStateException("phsms.security.jwt-signing-jwk must be a private P-256 EC key");
        }
        if (key.getKeyID() == null || key.getKeyID().isBlank()) {
            throw new IllegalStateException("phsms.security.jwt-signing-jwk must have a kid");
        }
        return new SigningKey(key);
    }
}
