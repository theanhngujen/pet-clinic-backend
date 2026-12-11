package vn.phsms.identity.internal.session;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** TC-SEC-074 (NFR-SEC-09, THR-08): refresh tokens are long, random and opaque. */
@Tag("NFR-SEC-09")
class RefreshTokensTest {

    private static final int SAMPLES = 10_000;

    @Test
    void tc_sec_074_tokensAreAtLeast128RandomBitsAndOpaque() {
        Set<String> seen = new HashSet<>();
        int[] ones = new int[256];
        for (int i = 0; i < SAMPLES; i++) {
            String token = RefreshTokens.newToken();
            assertThat(token).matches("[A-Za-z0-9_-]{43}");
            assertThat(seen.add(token)).as("unique").isTrue();
            byte[] bytes = Base64.getUrlDecoder().decode(token);
            assertThat(bytes).hasSize(32);
            for (int bit = 0; bit < 256; bit++) {
                ones[bit] += (bytes[bit / 8] >> (bit % 8)) & 1;
            }
        }
        // Every bit position is set about half the time (expected 5000, sd 50; 8 sd tolerance).
        for (int bit = 0; bit < 256; bit++) {
            assertThat(ones[bit]).as("bit %s", bit).isBetween(4600, 5400);
        }
    }

    @Test
    void storedFormIsAHashThatRevealsNothingOfTheToken() {
        String token = RefreshTokens.newToken();

        String hash = RefreshTokens.hash(token);

        assertThat(hash).matches("[0-9a-f]{64}").doesNotContain(token);
        assertThat(RefreshTokens.hash(token)).isEqualTo(hash);
        // SHA-256 of the ASCII string "abc", FIPS 180-2 test vector.
        assertThat(RefreshTokens.hash("abc")).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }
}
