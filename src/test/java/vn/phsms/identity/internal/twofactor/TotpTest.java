package vn.phsms.identity.internal.twofactor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.junit.jupiter.api.Test;

/** RFC 6238 TOTP and RFC 4648 base32 as authenticator apps use them (FR-AUTH-006). */
class TotpTest {

    /** The RFC 6238 appendix B SHA-1 seed. */
    private static final byte[] SEED = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    @Test
    void codesMatchTheRfc6238TestVectorsTruncatedToSixDigits() {
        // Appendix B lists 8 digits; authenticator apps show the last 6.
        assertThat(Totp.code(SEED, Totp.step(Instant.ofEpochSecond(59)))).isEqualTo("287082");
        assertThat(Totp.code(SEED, Totp.step(Instant.ofEpochSecond(1111111109)))).isEqualTo("081804");
        assertThat(Totp.code(SEED, Totp.step(Instant.ofEpochSecond(1234567890)))).isEqualTo("005924");
        assertThat(Totp.code(SEED, Totp.step(Instant.ofEpochSecond(2000000000)))).isEqualTo("279037");
    }

    @Test
    void oneStepOfDriftIsAcceptedEitherWayButNotTwo() {
        Instant now = Instant.ofEpochSecond(1234567890);
        long step = Totp.step(now);

        assertThat(Totp.matchingStep(SEED, Totp.code(SEED, step - 1), now, null)).hasValue(step - 1);
        assertThat(Totp.matchingStep(SEED, Totp.code(SEED, step + 1), now, null)).hasValue(step + 1);
        assertThat(Totp.matchingStep(SEED, Totp.code(SEED, step - 2), now, null)).isEmpty();
        assertThat(Totp.matchingStep(SEED, Totp.code(SEED, step + 2), now, null)).isEmpty();
    }

    @Test
    void aStepAtOrBeforeTheLastUsedOneIsNeverAcceptedAgain() {
        Instant now = Instant.ofEpochSecond(1234567890);
        long step = Totp.step(now);

        assertThat(Totp.matchingStep(SEED, Totp.code(SEED, step), now, step)).isEmpty();
        assertThat(Totp.matchingStep(SEED, Totp.code(SEED, step), now, step - 1)).hasValue(step);
    }

    @Test
    void malformedCodesNeverMatch() {
        Instant now = Instant.ofEpochSecond(59);

        assertThat(Totp.matchingStep(SEED, null, now, null)).isEmpty();
        assertThat(Totp.matchingStep(SEED, "28708", now, null)).isEmpty();
        assertThat(Totp.matchingStep(SEED, "94287082", now, null)).isEmpty();
        assertThat(Totp.matchingStep(SEED, "28708x", now, null)).isEmpty();
    }

    @Test
    void base32FollowsRfc4648WithoutPadding() {
        assertThat(Base32.encode("".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(Base32.encode("f".getBytes(StandardCharsets.US_ASCII))).isEqualTo("MY");
        assertThat(Base32.encode("fo".getBytes(StandardCharsets.US_ASCII))).isEqualTo("MZXQ");
        assertThat(Base32.encode("foo".getBytes(StandardCharsets.US_ASCII))).isEqualTo("MZXW6");
        assertThat(Base32.encode("foob".getBytes(StandardCharsets.US_ASCII))).isEqualTo("MZXW6YQ");
        assertThat(Base32.encode("fooba".getBytes(StandardCharsets.US_ASCII))).isEqualTo("MZXW6YTB");
        assertThat(Base32.encode("foobar".getBytes(StandardCharsets.US_ASCII))).isEqualTo("MZXW6YTBOI");
    }
}
