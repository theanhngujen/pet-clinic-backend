package vn.phsms.identity.internal.user;

/** Outcome of {@link Users#resetPassword}. */
public sealed interface PasswordReset {

    /** The password changed; {@code notifyPhone} is the verified phone to tell, or null when there is none. */
    record Changed(String notifyPhone) implements PasswordReset {
    }

    /** The user is no longer active (closed or administratively locked since the code was sent). */
    record NotActive() implements PasswordReset {
    }
}
