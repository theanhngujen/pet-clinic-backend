package vn.phsms.identity.internal.twofactor;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import vn.phsms.audit.AuditWriter;
import vn.phsms.audit.AuditWriter.AuditEntry;
import vn.phsms.identity.internal.SecretHasher;
import vn.phsms.shared.ConflictException;
import vn.phsms.shared.RuleViolationException;

/**
 * The second-factor use cases (FR-AUTH-006, SDS 06 §2.1): TOTP enrolment with single-use recovery codes, its removal,
 * and checking a second factor at sign-in or step-up. Each loads a {@link SecondFactor}, invokes its transition and
 * saves it (Q09). SMS or email codes as a second factor wait for the organization 2FA policy.
 */
@Component
public class TwoFactor {

    /** How the user proves the second factor. */
    public enum Method { TOTP, RECOVERY_CODE }

    /** What the authenticator app needs: the base32 secret and the same as an {@code otpauth://} URI. */
    public record Enrolment(String secret, String otpauthUri) {
    }

    private static final String ISSUER = "PHSMS";
    private static final int SECRET_BYTES = 20;
    private static final String RECOVERY_CODE_PURPOSE = "recovery-code";
    private static final char[] RECOVERY_ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789".toCharArray();
    private static final String USER_ACCOUNT = "USER_ACCOUNT";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecondFactors factors;
    private final SecretHasher hasher;
    private final AuditWriter audit;
    private final Clock clock;

    TwoFactor(SecondFactors factors, SecretHasher hasher, AuditWriter audit, Clock clock) {
        this.factors = factors;
        this.hasher = hasher;
        this.audit = audit;
        this.clock = clock;
    }

    /** Whether the user has a confirmed second factor, so sign-in and step-up ask for it. */
    public boolean isEnrolled(UUID userId) {
        return factors.isConfirmed(userId);
    }

    /**
     * Starts TOTP enrolment with a new 160-bit secret, replacing a pending one. Refused with
     * {@code INVALID_STATE_TRANSITION} when TOTP is already enrolled: disable it first.
     */
    @Transactional
    public Enrolment enrol(UUID userId) {
        Optional<SecondFactor> existing = factors.findForUpdate(userId);
        if (existing.isPresent() && existing.get().isConfirmed()) {
            throw new ConflictException("INVALID_STATE_TRANSITION");
        }
        byte[] secret = new byte[SECRET_BYTES];
        RANDOM.nextBytes(secret);
        factors.save(SecondFactor.enrol(userId, secret, clock.instant()));
        audit.record(AuditEntry.success(userId, "TWO_FACTOR_ENROLMENT_STARTED", USER_ACCOUNT, userId, null));
        String base32 = Base32.encode(secret);
        return new Enrolment(base32, "otpauth://totp/" + ISSUER + "?secret=" + base32 + "&issuer=" + ISSUER
                + "&algorithm=SHA1&digits=" + Totp.DIGITS + "&period=" + Totp.PERIOD_SECONDS);
    }

    /**
     * Completes enrolment with the authenticator's current code and returns the recovery codes, in plain text this
     * once. {@code INVALID_STATE_TRANSITION} without a pending enrolment; {@code OTP_INVALID} for a wrong code.
     */
    @Transactional
    public List<String> confirm(UUID userId, String code) {
        SecondFactor factor = factors.findForUpdate(userId).filter(f -> !f.isConfirmed())
                .orElseThrow(() -> new ConflictException("INVALID_STATE_TRANSITION"));
        List<String> codes = new ArrayList<>();
        List<String> hashes = new ArrayList<>();
        for (int i = 0; i < SecondFactor.RECOVERY_CODE_COUNT; i++) {
            String recoveryCode = newRecoveryCode();
            codes.add(recoveryCode);
            hashes.add(recoveryCodeHash(userId, recoveryCode));
        }
        if (!factor.confirm(code, clock.instant(), hashes)) {
            throw new RuleViolationException("OTP_INVALID", null);
        }
        factors.save(factor);
        audit.record(AuditEntry.success(userId, "TWO_FACTOR_ENABLED", USER_ACCOUNT, userId, null));
        return List.copyOf(codes);
    }

    /** Removes TOTP and its recovery codes; the caller has checked the step-up. Refused when nothing is enrolled. */
    @Transactional
    public void disable(UUID userId) {
        factors.findForUpdate(userId).filter(SecondFactor::isConfirmed)
                .orElseThrow(() -> new ConflictException("INVALID_STATE_TRANSITION"));
        factors.delete(userId);
        audit.record(AuditEntry.success(userId, "TWO_FACTOR_DISABLED", USER_ACCOUNT, userId, null));
    }

    /**
     * FR-AUTH-005, THR-12: a password reset through a verified channel removes TOTP, pending or confirmed, with its
     * recovery codes, so a lost authenticator or one planted with a stolen token does not outlive the reset; the user
     * enrols again. Runs in the caller's transaction; true when a confirmed second factor was removed.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean removeForPasswordReset(UUID userId) {
        Optional<SecondFactor> found = factors.findForUpdate(userId);
        if (found.isEmpty()) {
            return false;
        }
        factors.delete(userId);
        boolean confirmed = found.get().isConfirmed();
        if (confirmed) {
            audit.record(AuditEntry.success(userId, "TWO_FACTOR_DISABLED", USER_ACCOUNT, userId, null));
        }
        return confirmed;
    }

    /**
     * Checks a second factor at sign-in or step-up, in the caller's transaction. A TOTP code is accepted once; a
     * recovery code is used up. False for anything else, including a user without a confirmed second factor.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean verify(UUID userId, Method method, String code) {
        Optional<SecondFactor> found = factors.findForUpdate(userId);
        if (found.isEmpty() || code == null) {
            return false;
        }
        SecondFactor factor = found.get();
        boolean accepted = switch (method) {
            case TOTP -> factor.verifyTotp(code, clock.instant());
            case RECOVERY_CODE -> factor.useRecoveryCode(recoveryCodeHash(userId, code));
        };
        if (accepted) {
            factors.save(factor);
        }
        return accepted;
    }

    /** {@code xxxxx-xxxxx} from 31 unambiguous characters: about 49 bits. */
    private static String newRecoveryCode() {
        StringBuilder code = new StringBuilder(11);
        for (int i = 0; i < 10; i++) {
            if (i == 5) {
                code.append('-');
            }
            code.append(RECOVERY_ALPHABET[RANDOM.nextInt(RECOVERY_ALPHABET.length)]);
        }
        return code.toString();
    }

    /** Case, spaces and the dash do not matter when a code is typed back. */
    private String recoveryCodeHash(UUID userId, String code) {
        String normalized = code.toLowerCase(Locale.ROOT).replaceAll("[\\s-]", "");
        return hasher.hash(RECOVERY_CODE_PURPOSE, userId + ":" + normalized);
    }
}
