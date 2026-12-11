package vn.phsms.identity.internal.user;

/** Why {@link Users#authenticate} refused. Unknown identifiers get the same answers as real users. */
public enum Refusal {
    /** Wrong password, or no active user with this verified phone or email. */
    INVALID_CREDENTIALS,
    /** Locked after repeated failures; this attempt was not checked and not counted. */
    LOCKED
}
