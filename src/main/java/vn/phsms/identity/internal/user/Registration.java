package vn.phsms.identity.internal.user;

import java.util.UUID;

/** Outcome of {@link Users#register}. */
public sealed interface Registration {

    /** The pending user and the phone contact to verify. Same ids when a pending phone was taken over. */
    record Registered(UUID userId, UUID phoneContactId) implements Registration {
    }

    /** The phone is verified by a user who is not closed (FR-AUTH-001 AC2). */
    record PhoneTaken() implements Registration {
    }
}
