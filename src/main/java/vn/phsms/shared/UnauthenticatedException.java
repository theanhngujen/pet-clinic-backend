package vn.phsms.shared;

import java.time.Duration;

/** 401 with a stable code: TOKEN_*, SESSION_REVOKED, INVALID_CREDENTIALS, ACCOUNT_LOCKED (SDS 05 §7). */
public class UnauthenticatedException extends ApiException {

    public UnauthenticatedException(String code) {
        this(code, null);
    }

    public UnauthenticatedException(String code, Duration retryAfter) {
        super(401, code, null, retryAfter);
    }
}
