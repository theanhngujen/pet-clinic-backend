package vn.phsms.identity.internal.session;

import org.springframework.security.core.AuthenticationException;

/** Carries a bearer token's rejection reason from {@link SessionAuthenticationManager} to the entry point. */
public final class SessionRejectedException extends AuthenticationException {

    private final SessionRejection reason;

    SessionRejectedException(SessionRejection reason) {
        super("access token rejected: " + reason);
        this.reason = reason;
    }

    public SessionRejection reason() {
        return reason;
    }
}
