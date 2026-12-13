package vn.phsms.shared;

import java.time.Duration;

/** {@code RATE_LIMITED} with the delay before a retry; logged at WARN (SDS 05 §7.1, NFR-SEC-06). */
public final class RateLimitedException extends DomainException {

    public RateLimitedException(Duration retryAfter) {
        super("RATE_LIMITED", null, retryAfter);
    }
}
