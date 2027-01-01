package vn.phsms.staff.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.phsms.shared.DomainException;

/**
 * Limits how many wrong passwords may be given for one username, so nobody can guess it. A username nobody has is
 * limited alike, so a refusal never tells whether it exists.
 *
 * <p>The limit for one client address is low. The one for all addresses together is higher, since anyone can use it up
 * and keep the staff member from signing in meanwhile: that takes several addresses. nginx limits how often one address
 * may try at all (deploy/nginx/phsms.conf).
 *
 * <p>The counts are kept in memory: there is one instance of the application, and a restart may forget them.
 */
@Component
class PasswordAttempts {

    private static final Logger log = LoggerFactory.getLogger(PasswordAttempts.class);
    private static final int LIMIT_FOR_ONE_ADDRESS = 10;
    private static final int LIMIT_FOR_ALL_ADDRESSES = 50;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    /** Keeps an attacker who tries ever more usernames from filling the memory. */
    private static final int MOST_COUNTS = 20_000;

    private final Clock clock;
    /** In the order they started, so the first one is always the next to end. */
    private final Map<Source, Count> counts = new LinkedHashMap<>();

    PasswordAttempts(Clock clock) {
        this.clock = clock;
    }

    /**
     * Counts an attempt before its password is checked, so attempts made at once cannot exceed the limit together. It
     * stays counted unless {@link #succeeded} is called. Fails with too-many-password-attempts, counting nothing, when
     * the limit is reached: also for the right password, or the answer would tell which one it is.
     */
    synchronized void begin(String username, String clientAddress) {
        var now = clock.instant();
        var ofAddress = new Source(username, clientAddress);
        var ofAll = new Source(username, null);
        if (attemptsOf(ofAddress, now) >= LIMIT_FOR_ONE_ADDRESS || attemptsOf(ofAll, now) >= LIMIT_FOR_ALL_ADDRESSES) {
            log.warn("Refused a password from {} after too many wrong ones for its username", clientAddress);
            throw new DomainException(
                    "too-many-password-attempts",
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many wrong passwords were given for this username; try again in " + WINDOW.toMinutes()
                            + " minutes");
        }
        add(ofAddress, now);
        add(ofAll, now);
    }

    /** Forgets the attempts for this username from this address and those of all addresses together. */
    synchronized void succeeded(String username, String clientAddress) {
        counts.remove(new Source(username, clientAddress));
        counts.remove(new Source(username, null));
    }

    /** Forgets the attempts for this username from every address. */
    synchronized void forget(String username) {
        counts.keySet().removeIf(source -> source.username().equals(username));
    }

    /** The attempts since the count started, or 0 when it is over, which also removes it. */
    private int attemptsOf(Source source, Instant now) {
        var count = counts.get(source);
        if (count == null) {
            return 0;
        }
        if (!now.isBefore(count.startedAt().plus(WINDOW))) {
            counts.remove(source);
            return 0;
        }
        return count.attempts();
    }

    private void add(Source source, Instant now) {
        counts.merge(source, new Count(now, 1), (count, _) -> new Count(count.startedAt(), count.attempts() + 1));
        if (counts.size() > MOST_COUNTS) {
            counts.remove(counts.keySet().iterator().next());
        }
    }

    /** A normalized username tried from one address, or from all of them when the address is null. */
    private record Source(String username, @Nullable String clientAddress) {}

    private record Count(Instant startedAt, int attempts) {}
}
