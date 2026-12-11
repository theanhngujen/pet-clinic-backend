package vn.phsms.identity.internal.user;

/** Outcome of {@link Users#verifyContact}. */
public enum ContactVerification {
    /** The contact is verified and a pending user is now active. */
    VERIFIED,
    /** Another user already holds this phone or email as verified; nothing changed (BR-DAT-012, no merge). */
    HELD_ELSEWHERE
}
