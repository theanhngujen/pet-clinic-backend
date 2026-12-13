package vn.phsms.shared;

import java.time.Duration;

/** The caller is not authenticated, with a stable code: TOKEN_*, SESSION_REVOKED, INVALID_CREDENTIALS, ACCOUNT_LOCKED (SDS 05 §7). */
public final class UnauthenticatedException extends DomainException {

    public UnauthenticatedException(String code) {
        this(code, null);
    }

    public UnauthenticatedException(String code, Duration retryAfter) {
        super(code, null, retryAfter);
    }
}
