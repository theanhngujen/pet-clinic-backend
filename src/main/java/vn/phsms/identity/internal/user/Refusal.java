package vn.phsms.identity.internal.user;

/**
 * Why {@link Users#authenticate}, {@link Users#reauthenticate} or {@link Users#completeSecondStep} refused. Unknown
 * identifiers get the same answers as real users.
 */
public enum Refusal {
    /** Wrong password, or no active user with this verified phone or email. */
    INVALID_CREDENTIALS,
    /** Wrong or already used second factor; it counts towards the same lockout as a wrong password. */
    SECOND_FACTOR_INVALID,
    /** Locked after repeated failures; this attempt was not checked and not counted. */
    LOCKED
}
