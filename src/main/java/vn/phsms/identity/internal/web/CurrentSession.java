package vn.phsms.identity.internal.web;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.phsms.identity.internal.session.VerifiedSession;

/** The verified session of the current authenticated request (SDS 06 §2.2: nothing else reads token claims). */
final class CurrentSession {

    private CurrentSession() {
    }

    static VerifiedSession get() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof VerifiedSession session)) {
            throw new IllegalStateException("No verified session: the operation must require a bearer token");
        }
        return session;
    }
}
