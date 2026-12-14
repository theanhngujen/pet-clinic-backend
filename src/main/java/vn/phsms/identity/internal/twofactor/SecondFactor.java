package vn.phsms.identity.internal.twofactor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * A user's TOTP second factor (FR-AUTH-006, SDS 06 §2.1): the secret, pending until a first code confirms it, and
 * the single-use recovery codes issued on confirmation, held as keyed hashes. It owns these rules (Q09); the secret
 * arrives decrypted and the recovery codes arrive hashed, so this type needs no framework.
 */
final class SecondFactor {

    static final int RECOVERY_CODE_COUNT = 10;

    private final UUID userId;
    private final byte[] secret;
    private final Instant createdAt;
    private Instant confirmedAt;
    private final List<String> recoveryCodeHashes;
    private Long lastUsedStep;

    SecondFactor(UUID userId, byte[] secret, Instant createdAt, Instant confirmedAt, List<String> recoveryCodeHashes,
                 Long lastUsedStep) {
        this.userId = Objects.requireNonNull(userId);
        this.secret = secret.clone();
        this.createdAt = Objects.requireNonNull(createdAt);
        this.confirmedAt = confirmedAt;
        this.recoveryCodeHashes = new ArrayList<>(recoveryCodeHashes);
        this.lastUsedStep = lastUsedStep;
    }

    /** A new secret, pending until {@link #confirm}. */
    static SecondFactor enrol(UUID userId, byte[] secret, Instant now) {
        return new SecondFactor(userId, secret, now, null, List.of(), null);
    }

    boolean isConfirmed() {
        return confirmedAt != null;
    }

    /**
     * Completes enrolment when {@code code} is the authenticator's current code; the recovery codes, already hashed,
     * replace any earlier ones. False for a wrong code.
     */
    boolean confirm(String code, Instant now, List<String> newRecoveryCodeHashes) {
        if (isConfirmed()) {
            throw new IllegalStateException("TOTP of user " + userId + " is already confirmed");
        }
        if (newRecoveryCodeHashes.size() != RECOVERY_CODE_COUNT) {
            throw new IllegalArgumentException("Expected " + RECOVERY_CODE_COUNT + " recovery codes");
        }
        if (!acceptCode(code, now)) {
            return false;
        }
        confirmedAt = now;
        recoveryCodeHashes.clear();
        recoveryCodeHashes.addAll(newRecoveryCodeHashes);
        return true;
    }

    /** A sign-in or step-up with a TOTP code; each code is accepted at most once. */
    boolean verifyTotp(String code, Instant now) {
        return isConfirmed() && acceptCode(code, now);
    }

    /** A sign-in or step-up with a recovery code, which is used up (TC-SEC-055). */
    boolean useRecoveryCode(String codeHash) {
        return isConfirmed() && recoveryCodeHashes.remove(codeHash);
    }

    UUID userId() {
        return userId;
    }

    byte[] secret() {
        return secret.clone();
    }

    Instant createdAt() {
        return createdAt;
    }

    Instant confirmedAt() {
        return confirmedAt;
    }

    List<String> recoveryCodeHashes() {
        return List.copyOf(recoveryCodeHashes);
    }

    Long lastUsedStep() {
        return lastUsedStep;
    }

    private boolean acceptCode(String code, Instant now) {
        OptionalLong step = Totp.matchingStep(secret, code, now, lastUsedStep);
        step.ifPresent(s -> lastUsedStep = s);
        return step.isPresent();
    }
}
