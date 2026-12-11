package vn.phsms.identity.internal.session;

import java.util.List;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Plugs {@link Sessions#verify} into Spring Security's bearer-token filter. A verified token becomes an
 * authentication whose principal is the {@link VerifiedSession}; a rejected one fails with its reason.
 */
@Component
public final class SessionAuthenticationManager implements AuthenticationManager {

    private final Sessions sessions;

    SessionAuthenticationManager(Sessions sessions) {
        this.sessions = sessions;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String bearer = authentication instanceof BearerTokenAuthenticationToken t ? t.getToken() : null;
        return switch (sessions.verify(bearer)) {
            case Sessions.Result.Accepted<VerifiedSession> a -> new SessionAuthentication(a.value());
            case Sessions.Result.Rejected<VerifiedSession> r -> throw new SessionRejectedException(r.reason());
        };
    }

    private static final class SessionAuthentication extends AbstractAuthenticationToken {

        private final VerifiedSession session;

        SessionAuthentication(VerifiedSession session) {
            super(List.of());
            this.session = session;
            setAuthenticated(true);
        }

        @Override
        public Object getCredentials() {
            return null;
        }

        @Override
        public VerifiedSession getPrincipal() {
            return session;
        }

        @Override
        public String getName() {
            return session.userId().toString();
        }
    }
}
