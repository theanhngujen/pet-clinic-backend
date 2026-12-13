package vn.phsms.identity.internal;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Keyed hashes for OTP codes, destinations and IP addresses (SDS 03 §5.1: stored only as hashes).
 * The pepper comes from the environment (NFR-SEC-10).
 */
@Component
public class SecretHasher {

    private final SecretKeySpec key;

    SecretHasher(@Value("${phsms.security.hash-pepper}") String pepper) {
        if (pepper == null || pepper.length() < 32) {
            throw new IllegalStateException("phsms.security.hash-pepper must be at least 32 characters");
        }
        this.key = new SecretKeySpec(pepper.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String hash(String purpose, String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            mac.update(purpose.getBytes(StandardCharsets.UTF_8));
            mac.update((byte) 0);
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Keyed hash of a client address for limits and audit; the address itself is never stored. */
    public String ipHash(String ip) {
        return ip == null ? null : hash("ip", ip);
    }

    public boolean matches(String purpose, String value, String expectedHash) {
        return MessageDigest.isEqual(hash(purpose, value).getBytes(StandardCharsets.US_ASCII),
                expectedHash.getBytes(StandardCharsets.US_ASCII));
    }
}
