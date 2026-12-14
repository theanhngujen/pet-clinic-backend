package vn.phsms.shared;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Field-level encryption of C1 secrets such as TOTP secrets and merchant credentials (SDS 06 §6, NFR-SEC-05,
 * NFR-SEC-10). AES-256-GCM envelope: each value gets its own data key, which is wrapped with a key-encryption key
 * (KEK) from the environment. The KEK's id is stored beside the ciphertext ({@code key_id}) so keys can rotate: new
 * values use the first configured key, older ones still decrypt with theirs. {@code context} (for example the table
 * and row id) is authenticated, so a ciphertext copied to another row does not decrypt.
 */
@Component
public class FieldEncryption {

    /** A ciphertext and the id of the key-encryption key that wraps its data key. */
    public record Encrypted(byte[] ciphertext, String keyId) {
    }

    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int WRAPPED_KEY_BYTES = 32 + TAG_BITS / 8;
    private static final byte FORMAT_VERSION = 1;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Map<String, SecretKey> keys;
    private final String activeKeyId;

    /**
     * @param keys comma-separated {@code keyId:base64Key} entries of 256-bit keys; the first one encrypts
     *             ({@code PHSMS_FIELD_ENCRYPTION_KEYS})
     */
    FieldEncryption(@Value("${phsms.security.field-encryption-keys}") String keys) {
        Map<String, SecretKey> parsed = new LinkedHashMap<>();
        for (String entry : keys.split(",")) {
            String[] parts = entry.strip().split(":", 2);
            if (parts.length != 2 || parts[0].isBlank()) {
                throw new IllegalStateException("phsms.security.field-encryption-keys entries must be keyId:base64Key");
            }
            byte[] key = Base64.getDecoder().decode(parts[1].strip());
            if (key.length != 32) {
                throw new IllegalStateException("field-encryption key " + parts[0] + " must be 256 bits");
            }
            if (parsed.put(parts[0].strip(), new SecretKeySpec(key, "AES")) != null) {
                throw new IllegalStateException("field-encryption key id " + parts[0] + " appears twice");
            }
        }
        this.keys = Map.copyOf(parsed);
        this.activeKeyId = parsed.keySet().iterator().next();
    }

    public Encrypted encrypt(byte[] plaintext, String context) {
        try {
            KeyGenerator generator = KeyGenerator.getInstance("AES");
            generator.init(256, RANDOM);
            SecretKey dataKey = generator.generateKey();
            byte[] aad = context.getBytes(StandardCharsets.UTF_8);
            byte[] keyNonce = nonce();
            byte[] wrappedKey = seal(keys.get(activeKeyId), keyNonce, dataKey.getEncoded(), aad);
            byte[] dataNonce = nonce();
            byte[] ciphertext = seal(dataKey, dataNonce, plaintext, aad);
            ByteBuffer out = ByteBuffer.allocate(1 + NONCE_BYTES + wrappedKey.length + NONCE_BYTES + ciphertext.length);
            out.put(FORMAT_VERSION).put(keyNonce).put(wrappedKey).put(dataNonce).put(ciphertext);
            return new Encrypted(out.array(), activeKeyId);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("field encryption failed", e);
        }
    }

    /** The plaintext; fails when the key is unknown, the context differs or the ciphertext was changed. */
    public byte[] decrypt(Encrypted encrypted, String context) {
        SecretKey kek = keys.get(encrypted.keyId());
        if (kek == null) {
            throw new IllegalStateException("unknown field-encryption key " + encrypted.keyId());
        }
        try {
            ByteBuffer in = ByteBuffer.wrap(encrypted.ciphertext());
            if (in.get() != FORMAT_VERSION) {
                throw new IllegalStateException("unknown field-encryption format");
            }
            byte[] aad = context.getBytes(StandardCharsets.UTF_8);
            byte[] keyNonce = take(in, NONCE_BYTES);
            byte[] dataKey = open(kek, keyNonce, take(in, WRAPPED_KEY_BYTES), aad);
            byte[] dataNonce = take(in, NONCE_BYTES);
            byte[] ciphertext = take(in, in.remaining());
            return open(new SecretKeySpec(dataKey, "AES"), dataNonce, ciphertext, aad);
        } catch (GeneralSecurityException | RuntimeException e) {
            throw new IllegalStateException("field decryption failed", e);
        }
    }

    private static byte[] seal(SecretKey key, byte[] nonce, byte[] plaintext, byte[] aad) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
        cipher.updateAAD(aad);
        return cipher.doFinal(plaintext);
    }

    private static byte[] open(SecretKey key, byte[] nonce, byte[] ciphertext, byte[] aad) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
        cipher.updateAAD(aad);
        return cipher.doFinal(ciphertext);
    }

    private static byte[] nonce() {
        byte[] nonce = new byte[NONCE_BYTES];
        RANDOM.nextBytes(nonce);
        return nonce;
    }

    private static byte[] take(ByteBuffer in, int length) {
        byte[] bytes = new byte[length];
        in.get(bytes);
        return bytes;
    }
}
