package vn.phsms.identity.internal.user;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import vn.phsms.identity.internal.SecretHasher;

/**
 * Failure counters for identifiers that match no active account. Without them the sixth attempt would
 * answer ACCOUNT_LOCKED only for real accounts and so reveal which phones and emails are registered
 * (FR-AUTH-003 AC3). In process (SDS 11 DA-03); keys are keyed hashes, never the identifier itself.
 */
@Component
class UnknownIdentifierLockouts {

    /** Entries untouched this long are dropped once the map grows past {@link #PRUNE_ABOVE}. */
    private static final Duration KEEP = Duration.ofHours(24);
    private static final int PRUNE_ABOVE = 10_000;

    private record Counter(int failures, Instant lockedUntil, Instant lastFailure) {
    }

    private final Clock clock;
    private final SecretHasher hasher;
    private final Map<String, Counter> counters = new ConcurrentHashMap<>();

    UnknownIdentifierLockouts(Clock clock, SecretHasher hasher) {
        this.clock = clock;
        this.hasher = hasher;
    }

    /** Remaining lock for this identifier, or null when it may try. */
    Duration lockRemaining(String identifier) {
        Instant now = clock.instant();
        Counter c = counters.get(key(identifier));
        return c == null || c.lockedUntil() == null || !c.lockedUntil().isAfter(now)
                ? null : Duration.between(now, c.lockedUntil());
    }

    void recordFailure(String identifier) {
        Instant now = clock.instant();
        if (counters.size() > PRUNE_ABOVE) {
            counters.values().removeIf(c -> c.lastFailure().plus(KEEP).isBefore(now));
        }
        counters.compute(key(identifier), (k, c) -> {
            int failures = c == null ? 1 : c.failures() + 1;
            Duration lock = Lockout.after(failures);
            return new Counter(failures, lock == null ? null : now.plus(lock), now);
        });
    }

    private String key(String identifier) {
        return hasher.hash("identifier", identifier.toLowerCase(java.util.Locale.ROOT));
    }
}
