package vn.phsms.shared;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * The actor of the current request, as the auth module authenticated it from the access token. It lives in
 * {@code shared} rather than in {@code auth} because auth calls the staff and customers facades to sign people in, so
 * those modules reading the actor from auth would form a module cycle.
 */
@Component
public class CurrentActor {

    /** The signed-in actor; fails with an authentication error when the request has none. */
    public Actor get() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Actor actor) {
            return actor;
        }
        throw new AuthenticationCredentialsNotFoundException("The request has no signed-in actor");
    }
}
