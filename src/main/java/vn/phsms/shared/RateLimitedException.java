package vn.phsms.shared;

import java.time.Duration;

/** 429 {@code RATE_LIMITED} with {@code Retry-After}; logged at WARN (SDS 05 §7.1, NFR-SEC-06). */
public class RateLimitedException extends ApiException {

    public RateLimitedException(Duration retryAfter) {
        super(429, "RATE_LIMITED", null, retryAfter);
    }
}
