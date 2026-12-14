package vn.phsms.identity.internal.user;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One User (glossary: User; SDS 06 §2.1): account status, profile, password hash, contacts and the sign-in
 * lockout. It owns the rules of these states (Q09); {@link Users} loads it, invokes a transition and saves it.
 * The password arrives already hashed, so this type needs no framework.
 */
final class UserAccount {

    enum Status { PENDING_VERIFICATION, ACTIVE, LOCKED, CLOSED }

    record Profile(String displayName, String locale, String privacyNoticeVersion) {
    }

    /** A phone or email of the user. Verified and active, it belongs to this identity only (BR-DAT-012). */
    record Contact(UUID id, String type, String value, boolean primary, Instant verifiedAt, boolean active,
                   Instant createdAt) {

        boolean isVerifiedPhone() {
            return type.equals(PHONE) && verifiedAt != null && active;
        }
    }

    static final String PHONE = "PHONE";
    static final String EMAIL = "EMAIL";

    private final UUID id;
    private final Instant createdAt;
    private Status status;
    private Profile profile;
    private String passwordHash;
    private Instant passwordChangedAt;
    private int failedSignIns;
    private Instant lockedUntil;
    private final List<Contact> contacts;

    UserAccount(UUID id, Status status, Profile profile, String passwordHash, Instant passwordChangedAt,
                int failedSignIns, Instant lockedUntil, List<Contact> contacts, Instant createdAt) {
        this.id = Objects.requireNonNull(id);
        this.status = Objects.requireNonNull(status);
        this.profile = Objects.requireNonNull(profile);
        this.passwordHash = Objects.requireNonNull(passwordHash);
        this.passwordChangedAt = Objects.requireNonNull(passwordChangedAt);
        this.failedSignIns = failedSignIns;
        this.lockedUntil = lockedUntil;
        this.contacts = new ArrayList<>(contacts);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    /** FR-AUTH-001: a new user waits for verification of its primary phone; {@code email} may be null. */
    static UserAccount register(UUID id, Profile profile, String passwordHash, UUID phoneId, String phone,
                                UUID emailId, String email, Instant now) {
        UserAccount account = new UserAccount(id, Status.PENDING_VERIFICATION, profile, passwordHash, now, 0, null,
                List.of(new Contact(phoneId, PHONE, phone, true, null, true, now)), now);
        account.addEmail(emailId, email, now);
        return account;
    }

    /**
     * FR-AUTH-001: registering a phone that is still pending takes the pending user over: profile and password are
     * replaced and earlier unverified emails dropped (one pending user per phone).
     */
    void retakeRegistration(Profile newProfile, String newPasswordHash, UUID emailId, String email, Instant now) {
        if (status != Status.PENDING_VERIFICATION) {
            throw new IllegalStateException("Only a pending registration can be taken over: " + status);
        }
        profile = Objects.requireNonNull(newProfile);
        passwordHash = Objects.requireNonNull(newPasswordHash);
        passwordChangedAt = now;
        contacts.replaceAll(c -> c.type().equals(EMAIL) && c.verifiedAt() == null
                ? new Contact(c.id(), c.type(), c.value(), c.primary(), null, false, c.createdAt()) : c);
        addEmail(emailId, email, now);
    }

    /** FR-AUTH-002: marks the contact verified; a pending user becomes active. */
    void verifyContact(UUID contactId, Instant now) {
        int index = indexOf(contactId);
        Contact c = contacts.get(index);
        contacts.set(index, new Contact(c.id(), c.type(), c.value(), c.primary(), now, c.active(), c.createdAt()));
        if (status == Status.PENDING_VERIFICATION) {
            status = Status.ACTIVE;
        }
    }

    /** Remaining sign-in lock, if any (FR-AUTH-003 AC2). */
    Optional<Duration> lockRemaining(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now) ? Optional.of(Duration.between(now, lockedUntil))
                : Optional.empty();
    }

    /**
     * FR-AUTH-003 AC2: counts a wrong password and returns the lock it starts, if any. Only the first lock of a
     * streak names the phone to notify, so relocks cannot be used to send SMS at will (THR-12).
     */
    Optional<NewLock> recordFailedSignIn(Instant now) {
        failedSignIns++;
        Duration lock = Lockout.after(failedSignIns);
        lockedUntil = lock == null ? null : now.plus(lock);
        if (lock == null) {
            return Optional.empty();
        }
        String notify = failedSignIns == Lockout.LOCK_AFTER_FAILURES ? verifiedPhone().orElse(null) : null;
        return Optional.of(new NewLock(lock, notify));
    }

    void recordSuccessfulSignIn() {
        failedSignIns = 0;
        lockedUntil = null;
    }

    /**
     * FR-AUTH-005: a new password chosen through a verified channel. It also clears the sign-in lockout (SDS 06 §2.1
     * lockout row), since the owner has just proved control of the account.
     */
    void resetPassword(String newPasswordHash, Instant now) {
        if (status != Status.ACTIVE) {
            throw new IllegalStateException("Only an active user can reset the password: " + status);
        }
        passwordHash = Objects.requireNonNull(newPasswordHash);
        passwordChangedAt = now;
        failedSignIns = 0;
        lockedUntil = null;
    }

    /** A verified, active contact whose value is {@code address}; emails match in any case. */
    Optional<Contact> verifiedContact(String address) {
        return contacts.stream().filter(c -> c.verifiedAt() != null && c.active())
                .filter(c -> c.type().equals(EMAIL) ? c.value().equalsIgnoreCase(address) : c.value().equals(address))
                .findFirst();
    }

    /** A stronger hash of the same password (SDS 06 §2.1); the time the password was chosen stays. */
    void rehashPassword(String newPasswordHash) {
        passwordHash = Objects.requireNonNull(newPasswordHash);
    }

    Optional<Contact> phone() {
        return contacts.stream().filter(c -> c.type().equals(PHONE) && c.active())
                .max(Comparator.comparing(Contact::primary));
    }

    Optional<String> verifiedPhone() {
        return contacts.stream().filter(Contact::isVerifiedPhone).max(Comparator.comparing(Contact::primary))
                .map(Contact::value);
    }

    UUID id() {
        return id;
    }

    Status status() {
        return status;
    }

    Profile profile() {
        return profile;
    }

    String passwordHash() {
        return passwordHash;
    }

    Instant passwordChangedAt() {
        return passwordChangedAt;
    }

    int failedSignIns() {
        return failedSignIns;
    }

    Instant lockedUntil() {
        return lockedUntil;
    }

    Instant createdAt() {
        return createdAt;
    }

    List<Contact> contacts() {
        return List.copyOf(contacts);
    }

    private void addEmail(UUID emailId, String email, Instant now) {
        if (email != null) {
            contacts.add(new Contact(Objects.requireNonNull(emailId), EMAIL, email, false, null, true, now));
        }
    }

    private int indexOf(UUID contactId) {
        for (int i = 0; i < contacts.size(); i++) {
            if (contacts.get(i).id().equals(contactId)) {
                return i;
            }
        }
        throw new IllegalArgumentException("Contact " + contactId + " is not a contact of user " + id);
    }
}
