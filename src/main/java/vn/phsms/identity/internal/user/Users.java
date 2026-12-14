package vn.phsms.identity.internal.user;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import vn.phsms.identity.internal.user.UserAccount.Profile;
import vn.phsms.shared.Ids;

/**
 * The User module's use cases (glossary: User; SDS 06 §2.1). Each loads a {@link UserAccount}, invokes its
 * transition and saves it (Q09). Every operation joins the caller's transaction, so the caller's OTP, consent and
 * audit writes commit or roll back with it. Callers keep the audit events and messages; the results say what
 * happened.
 */
@Component
public class Users {

    private final UserAccounts accounts;
    private final Clock clock;
    private final PasswordEncoder passwords;
    private final UnknownIdentifierLockouts unknownLockouts;
    /** Verified against when the identifier is unknown, so both failures cost one Argon2id run (FR-AUTH-003 AC3). */
    private final String dummyHash;

    Users(UserAccounts accounts, Clock clock, PasswordEncoder passwords, UnknownIdentifierLockouts unknownLockouts) {
        this.accounts = accounts;
        this.clock = clock;
        this.passwords = passwords;
        this.unknownLockouts = unknownLockouts;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    /**
     * FR-AUTH-001: creates the user in {@code PENDING_VERIFICATION} with its phone and optional email, or takes
     * over the user that registered the same phone and is still pending. Call it while holding the OTP destination
     * lock for the phone, which serialises two registrations of the same number.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Registration register(NewUser user) {
        if (accounts.phoneVerifiedByOpenUser(user.phone())) {
            return new Registration.PhoneTaken();
        }
        Instant now = clock.instant();
        Profile profile = new Profile(user.displayName(), user.locale(), user.privacyNoticeVersion());
        String hash = passwords.encode(user.password());
        UUID emailId = user.email() == null ? null : Ids.newId(clock);
        Optional<UserAccount> pending = accounts.findPendingByPhone(user.phone());
        UserAccount account;
        if (pending.isPresent()) {
            account = pending.get();
            account.retakeRegistration(profile, hash, emailId, user.email(), now);
        } else {
            account = UserAccount.register(Ids.newId(clock), profile, hash, Ids.newId(clock), user.phone(), emailId,
                    user.email(), now);
        }
        accounts.save(account, now);
        return new Registration.Registered(account.id(), account.phone().orElseThrow().id());
    }

    /**
     * FR-AUTH-002: marks the contact verified and activates its user if pending. When another user verifies the
     * same contact concurrently, the unique index decides and this throws {@code ConflictException("DUPLICATE")}.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ContactVerification verifyContact(UUID contactId) {
        if (accounts.verifiedElsewhere(contactId)) {
            return ContactVerification.HELD_ELSEWHERE;
        }
        Instant now = clock.instant();
        UserAccount account = accounts.findByContact(contactId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown contact " + contactId));
        account.verifyContact(contactId, now);
        accounts.save(account, now);
        return ContactVerification.VERIFIED;
    }

    /**
     * FR-AUTH-003: checks the password of the active user with this verified phone or email, with progressive
     * lockout. Unknown identifiers cost the same and lock the same. Attempts during a lock are neither checked nor
     * counted, so they cannot extend it. Success clears the failure count and rehashes an outdated password hash.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Authentication authenticate(String identifier, String password) {
        return authenticate(identifier, password, userId -> false);
    }

    /**
     * As {@link #authenticate(String, String)}, but when {@code secondStepFollows} is true for the user a right
     * password keeps the failure count: {@link #completeSecondStep} clears it once the second factor is right too,
     * so a known password cannot be used to reset the lockout between second-factor guesses (THR-12).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Authentication authenticate(String identifier, String password, Predicate<UUID> secondStepFollows) {
        Instant now = clock.instant();
        Optional<UserAccount> found = accounts.findActiveByIdentifier(identifier);
        UUID userId = found.map(UserAccount::id).orElse(null);
        Duration locked = found.isPresent() ? found.get().lockRemaining(now).orElse(null)
                : unknownLockouts.lockRemaining(identifier);
        if (locked != null) {
            return new Authentication.Refused(userId, Refusal.LOCKED, locked, null);
        }
        boolean matches = passwords.matches(password, found.map(UserAccount::passwordHash).orElse(dummyHash));
        if (found.isEmpty()) {
            unknownLockouts.recordFailure(identifier);
            return new Authentication.Refused(null, Refusal.INVALID_CREDENTIALS, null, null);
        }
        UserAccount account = found.get();
        if (!matches) {
            NewLock lock = account.recordFailedSignIn(now).orElse(null);
            accounts.save(account, now);
            return new Authentication.Refused(userId, Refusal.INVALID_CREDENTIALS, null, lock);
        }
        if (!secondStepFollows.test(userId)) {
            account.recordSuccessfulSignIn();
        }
        if (passwords.upgradeEncoding(account.passwordHash())) {
            // Argon2id parameters changed since this hash was made (SDS 06 §2.1).
            account.rehashPassword(passwords.encode(password));
        }
        accounts.save(account, now);
        return new Authentication.Authenticated(userId);
    }

    /**
     * FR-AUTH-005: the verified phone or email {@code identifier} of an active user, through which a reset code may
     * be sent; empty for anything else, which the caller must answer the same way (FR-AUTH-005 AC2).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<RecoveryContact> findRecoveryContact(String identifier) {
        return accounts.findActiveByIdentifier(identifier).flatMap(account -> account.verifiedContact(identifier)
                .map(c -> new RecoveryContact(account.id(), c.id(), c.value())));
    }

    /**
     * FR-AUTH-005: sets the password chosen after a recovery code matched and clears the sign-in lockout. The caller
     * ends the user's sessions and notifies the returned phone.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public PasswordReset resetPassword(UUID userId, String newPassword) {
        Optional<UserAccount> found = accounts.findById(userId).filter(a -> a.status() == UserAccount.Status.ACTIVE);
        if (found.isEmpty()) {
            return new PasswordReset.NotActive();
        }
        Instant now = clock.instant();
        UserAccount account = found.get();
        account.resetPassword(passwords.encode(newPassword), now);
        accounts.save(account, now);
        return new PasswordReset.Changed(account.verifiedPhone().orElse(null));
    }

    /**
     * Step-up (BR-SEC-010) and TOTP enrolment: checks the password of a signed-in user with the same lockout as
     * sign-in, so a stolen access token cannot be used to guess the password or to act alone. A user that is no
     * longer active is refused. When {@code secondStepFollows}, a right password keeps the failure count and
     * {@link #completeSecondStep} clears it; otherwise a right password clears it as a sign-in does.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Authentication reauthenticate(UUID userId, String password, boolean secondStepFollows) {
        Instant now = clock.instant();
        Optional<UserAccount> found = accounts.findById(userId).filter(a -> a.status() == UserAccount.Status.ACTIVE);
        if (found.isEmpty()) {
            passwords.matches(password, dummyHash);
            return new Authentication.Refused(userId, Refusal.INVALID_CREDENTIALS, null, null);
        }
        UserAccount account = found.get();
        Duration locked = account.lockRemaining(now).orElse(null);
        if (locked != null) {
            return new Authentication.Refused(userId, Refusal.LOCKED, locked, null);
        }
        if (!passwords.matches(password, account.passwordHash())) {
            NewLock lock = account.recordFailedSignIn(now).orElse(null);
            accounts.save(account, now);
            return new Authentication.Refused(userId, Refusal.INVALID_CREDENTIALS, null, lock);
        }
        if (!secondStepFollows) {
            account.recordSuccessfulSignIn();
            accounts.save(account, now);
        }
        return new Authentication.Authenticated(userId);
    }

    /**
     * FR-AUTH-006, BR-SEC-010: the second step of a sign-in or step-up whose password was right. Refused when the user
     * is no longer active or is locked, which may have happened since the password step; then {@code factor} is not
     * checked. A wrong factor counts as a failed sign-in with the same lockout; a right one clears the failures.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Authentication completeSecondStep(UUID userId, BooleanSupplier factor) {
        Instant now = clock.instant();
        Optional<UserAccount> found = accounts.findById(userId).filter(a -> a.status() == UserAccount.Status.ACTIVE);
        if (found.isEmpty()) {
            return new Authentication.Refused(userId, Refusal.INVALID_CREDENTIALS, null, null);
        }
        UserAccount account = found.get();
        Duration locked = account.lockRemaining(now).orElse(null);
        if (locked != null) {
            return new Authentication.Refused(userId, Refusal.LOCKED, locked, null);
        }
        if (!factor.getAsBoolean()) {
            NewLock lock = account.recordFailedSignIn(now).orElse(null);
            accounts.save(account, now);
            return new Authentication.Refused(userId, Refusal.SECOND_FACTOR_INVALID, null, lock);
        }
        account.recordSuccessfulSignIn();
        accounts.save(account, now);
        return new Authentication.Authenticated(userId);
    }
}
