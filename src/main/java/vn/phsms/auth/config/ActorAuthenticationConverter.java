package vn.phsms.auth.config;

import java.util.UUID;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;
import vn.phsms.auth.service.AccessTokens;
import vn.phsms.shared.Actor;
import vn.phsms.shared.Role;
import vn.phsms.staff.StaffFacade;

/**
 * Reads the actor from a verified access token issued by {@link AccessTokens}. A staff member is looked up on every
 * request, so their Clinic is always the current one and a staff member who no longer exists or may no longer act is
 * refused as unauthenticated even though their token has not expired.
 */
@Component
class ActorAuthenticationConverter implements Converter<Jwt, ActorAuthentication> {

    private final StaffFacade staff;

    ActorAuthenticationConverter(StaffFacade staff) {
        this.staff = staff;
    }

    @Override
    public ActorAuthentication convert(Jwt jwt) {
        var subject = jwt.getSubject();
        var claimedRole = jwt.getClaimAsString(AccessTokens.ROLE_CLAIM);
        if (subject == null || claimedRole == null) {
            throw new InvalidBearerTokenException("The access token names no actor");
        }
        UUID id;
        Role role;
        try {
            id = UUID.fromString(subject);
            role = Role.valueOf(claimedRole);
        } catch (IllegalArgumentException e) {
            throw new InvalidBearerTokenException("The access token names no valid actor", e);
        }
        if (role == Role.CUSTOMER) {
            return new ActorAuthentication(new Actor(id, role, null));
        }
        var staffMember = staff.findActive(id)
                .orElseThrow(() -> new InvalidBearerTokenException("The access token's staff member may not act"));
        return new ActorAuthentication(new Actor(staffMember.id(), staffMember.role(), staffMember.clinicId()));
    }
}
