package vn.phsms.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;

/** AES-256-GCM envelope encryption of C1 secrets with rotating key-encryption keys (SDS 06 §6, NFR-SEC-05). */
class FieldEncryptionTest {

    private static String key(int fill) {
        byte[] bytes = new byte[32];
        java.util.Arrays.fill(bytes, (byte) fill);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static final byte[] SECRET = "totp secret bytes".getBytes(StandardCharsets.UTF_8);

    @Test
    void roundTripsWithTheFirstKeyAndHidesThePlaintext() {
        var encryption = new FieldEncryption("k2:" + key(2) + ", k1:" + key(1));

        FieldEncryption.Encrypted encrypted = encryption.encrypt(SECRET, "iam.totp_secret:u1");

        assertThat(encrypted.keyId()).isEqualTo("k2");
        assertThat(new String(encrypted.ciphertext(), StandardCharsets.ISO_8859_1))
                .doesNotContain("totp secret bytes");
        assertThat(encryption.decrypt(encrypted, "iam.totp_secret:u1")).isEqualTo(SECRET);
        // A fresh data key and nonces each time: equal secrets do not look equal.
        assertThat(encryption.encrypt(SECRET, "iam.totp_secret:u1").ciphertext()).isNotEqualTo(encrypted.ciphertext());
    }

    @Test
    void valuesEncryptedWithAnOlderKeyStillDecryptAfterRotation() {
        var before = new FieldEncryption("k1:" + key(1));
        var after = new FieldEncryption("k2:" + key(2) + ",k1:" + key(1));

        FieldEncryption.Encrypted old = before.encrypt(SECRET, "ctx");

        assertThat(after.decrypt(old, "ctx")).isEqualTo(SECRET);
    }

    @Test
    void anotherContextATamperedCiphertextOrAnUnknownKeyFail() {
        var encryption = new FieldEncryption("k1:" + key(1));
        FieldEncryption.Encrypted encrypted = encryption.encrypt(SECRET, "iam.totp_secret:u1");
        byte[] tampered = encrypted.ciphertext().clone();
        tampered[tampered.length - 1] ^= 1;

        assertThatThrownBy(() -> encryption.decrypt(encrypted, "iam.totp_secret:u2"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> encryption.decrypt(new FieldEncryption.Encrypted(tampered, "k1"), "iam.totp_secret:u1"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> encryption.decrypt(new FieldEncryption.Encrypted(encrypted.ciphertext(), "k9"),
                "iam.totp_secret:u1")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsKeysThatAreNot256BitsAndMalformedEntries() {
        assertThatThrownBy(() -> new FieldEncryption("k1:" + Base64.getEncoder().encodeToString(new byte[16])))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new FieldEncryption(key(1))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new FieldEncryption("k1:" + key(1) + ",k1:" + key(2)))
                .isInstanceOf(IllegalStateException.class);
    }
}
