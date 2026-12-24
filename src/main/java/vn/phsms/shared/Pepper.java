package vn.phsms.shared;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** The secret from {@code phsms.security.hash-pepper} that keys every hash, so a stolen database alone reveals none. */
@Component
public class Pepper {

    private static final int MINIMUM_LENGTH = 32;
    private static final String HMAC = "HmacSHA256";

    private final SecretKeySpec key;

    Pepper(@Value("${phsms.security.hash-pepper}") String pepper) {
        if (pepper.length() < MINIMUM_LENGTH) {
            throw new IllegalStateException(
                    "phsms.security.hash-pepper must have at least " + MINIMUM_LENGTH + " characters");
        }
        this.key = new SecretKeySpec(pepper.getBytes(StandardCharsets.UTF_8), HMAC);
    }

    /** The HMAC-SHA256 of the secret under the pepper, in Base64: 44 characters, the same for the same secret. */
    public String hash(CharSequence secret) {
        try {
            var mac = Mac.getInstance(HMAC);
            mac.init(key);
            return Base64.getEncoder()
                    .encodeToString(mac.doFinal(secret.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }
}
