package vn.phsms.staff.security;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Hashes passwords with the pepper from configuration: the password is first keyed with HMAC-SHA256 under the pepper,
 * then hashed with salted BCrypt. A stolen database alone is not enough to guess passwords offline, and the HMAC keeps
 * the BCrypt input under its 72-byte limit whatever the password's length.
 */
@Component
class PepperedPasswordEncoder implements PasswordEncoder {

    private static final int MINIMUM_PEPPER_LENGTH = 32;
    private static final String HMAC = "HmacSHA256";

    private final SecretKeySpec pepper;
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    PepperedPasswordEncoder(@Value("${phsms.security.hash-pepper}") String pepper) {
        if (pepper.length() < MINIMUM_PEPPER_LENGTH) {
            throw new IllegalStateException(
                    "phsms.security.hash-pepper must have at least " + MINIMUM_PEPPER_LENGTH + " characters");
        }
        this.pepper = new SecretKeySpec(pepper.getBytes(StandardCharsets.UTF_8), HMAC);
    }

    @Override
    public String encode(CharSequence rawPassword) {
        return bcrypt.encode(peppered(rawPassword));
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        return bcrypt.matches(peppered(rawPassword), encodedPassword);
    }

    private String peppered(CharSequence rawPassword) {
        try {
            var mac = Mac.getInstance(HMAC);
            mac.init(pepper);
            var keyed = mac.doFinal(rawPassword.toString().getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(keyed);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }
}
