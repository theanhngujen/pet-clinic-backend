package vn.phsms.identity.internal.twofactor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

/** A user's TOTP second factor and its recovery codes (FR-AUTH-006, Q09). */
class SecondFactorTest {

    private static final byte[] SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
    private static final Instant T0 = Instant.parse("2026-12-14T08:00:00Z");
    private static final List<String> HASHES = IntStream.range(0, 10).mapToObj(i -> "hash-" + i).toList();

    private static String codeAt(Instant at) {
        return Totp.code(SECRET, Totp.step(at));
    }

    private static SecondFactor confirmed() {
        SecondFactor factor = SecondFactor.enrol(UUID.randomUUID(), SECRET, T0);
        assertThat(factor.confirm(codeAt(T0), T0, HASHES)).isTrue();
        return factor;
    }

    @Test
    void aPendingFactorProvesNothingUntilConfirmed() {
        SecondFactor factor = SecondFactor.enrol(UUID.randomUUID(), SECRET, T0);

        assertThat(factor.isConfirmed()).isFalse();
        assertThat(factor.verifyTotp(codeAt(T0), T0)).isFalse();
        assertThat(factor.useRecoveryCode("hash-0")).isFalse();
        assertThat(factor.recoveryCodeHashes()).isEmpty();
    }

    @Test
    void aWrongCodeDoesNotConfirm() {
        SecondFactor factor = SecondFactor.enrol(UUID.randomUUID(), SECRET, T0);

        assertThat(factor.confirm(codeAt(T0.plus(Duration.ofMinutes(5))), T0, HASHES)).isFalse();
        assertThat(factor.isConfirmed()).isFalse();
        assertThat(factor.recoveryCodeHashes()).isEmpty();
    }

    @Test
    void confirmingKeepsTheRecoveryCodesAndBurnsTheConfirmationCode() {
        SecondFactor factor = confirmed();

        assertThat(factor.confirmedAt()).isEqualTo(T0);
        assertThat(factor.recoveryCodeHashes()).isEqualTo(HASHES);
        // The code that confirmed cannot sign in as well.
        assertThat(factor.verifyTotp(codeAt(T0), T0)).isFalse();
        assertThatThrownBy(() -> factor.confirm(codeAt(T0), T0, HASHES)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void eachTotpCodeWorksOnce() {
        SecondFactor factor = confirmed();
        Instant later = T0.plusSeconds(30);

        assertThat(factor.verifyTotp(codeAt(later), later)).isTrue();
        assertThat(factor.verifyTotp(codeAt(later), later)).isFalse();
        assertThat(factor.lastUsedStep()).isEqualTo(Totp.step(later));
    }

    @Test
    void tc_sec_055_aRecoveryCodeIsUsedUp() {
        SecondFactor factor = confirmed();

        assertThat(factor.useRecoveryCode("hash-3")).isTrue();
        assertThat(factor.useRecoveryCode("hash-3")).isFalse();
        assertThat(factor.recoveryCodeHashes()).hasSize(9).doesNotContain("hash-3");
        assertThat(factor.useRecoveryCode("unknown")).isFalse();
    }
}
