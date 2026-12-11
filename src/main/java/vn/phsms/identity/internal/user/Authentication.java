package vn.phsms.identity.internal.user;

import java.time.Duration;
import java.util.UUID;

/** Outcome of {@link Users#authenticate}. */
public sealed interface Authentication {

    record Authenticated(UUID userId) implements Authentication {
    }

    /**
     * @param userId     the user the identifier names, or null when it names no active user
     * @param retryAfter remaining lock for {@link Refusal#LOCKED}, otherwise null
     * @param newLock    the lock this failure started on a real user, otherwise null
     */
    record Refused(UUID userId, Refusal reason, Duration retryAfter, NewLock newLock) implements Authentication {
    }
}
