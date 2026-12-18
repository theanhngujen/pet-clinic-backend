package vn.phsms.auth.config;

import java.io.Serial;
import java.util.List;
import java.util.UUID;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import vn.phsms.auth.service.AccessTokens;
import vn.phsms.shared.Actor;
import vn.phsms.shared.Role;

/** An authenticated access token: its principal is the {@link Actor}, its one authority the actor's role. */
final class ActorAuthentication extends AbstractAuthenticationToken {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Actor actor;

    private ActorAuthentication(Actor actor) {
        super(List.of(new SimpleGrantedAuthority(actor.role().authority())));
        this.actor = actor;
        setAuthenticated(true);
    }

    /** Reads the actor from a verified access token issued by {@link AccessTokens}. */
    static ActorAuthentication of(Jwt jwt) {
        var subject = jwt.getSubject();
        var role = jwt.getClaimAsString(AccessTokens.ROLE_CLAIM);
        if (subject == null || role == null) {
            throw new InvalidBearerTokenException("The access token names no actor");
        }
        try {
            return new ActorAuthentication(new Actor(UUID.fromString(subject), Role.valueOf(role)));
        } catch (IllegalArgumentException e) {
            throw new InvalidBearerTokenException("The access token names no valid actor", e);
        }
    }

    @Override
    public Actor getPrincipal() {
        return actor;
    }

    @Override
    public Object getCredentials() {
        return "";
    }
}
