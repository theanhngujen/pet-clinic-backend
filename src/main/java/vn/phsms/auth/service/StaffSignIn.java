package vn.phsms.auth.service;

import java.time.Clock;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vn.phsms.auth.entity.App;
import vn.phsms.shared.Actor;
import vn.phsms.shared.DomainException;
import vn.phsms.staff.ActiveStaffMember;
import vn.phsms.staff.StaffFacade;

@Service
public class StaffSignIn {

    private static final Logger log = LoggerFactory.getLogger(StaffSignIn.class);

    private final StaffFacade staff;
    private final SignInService signIns;
    private final AccessTokens accessTokens;
    private final Clock clock;

    StaffSignIn(StaffFacade staff, SignInService signIns, AccessTokens accessTokens, Clock clock) {
        this.staff = staff;
        this.signIns = signIns;
        this.accessTokens = accessTokens;
        this.clock = clock;
    }

    /**
     * Signs a staff member in. A wrong username and a wrong password give the same invalid-credentials error. Fails as
     * {@link StaffFacade#authenticate} does after too many wrong ones.
     */
    public IssuedTokens signIn(String username, String password, String clientAddress) {
        var startedAt = clock.instant();
        var staffMember = staff.authenticate(username, password, clientAddress)
                .orElseThrow(() -> new DomainException(
                        "invalid-credentials", HttpStatus.UNAUTHORIZED, "The username or password is incorrect"));
        var refreshToken = signIns.startForStaffMember(staffMember, startedAt);
        if (refreshToken.isEmpty()) {
            // The staff member was changed meanwhile, perhaps their password: check it again.
            return signIn(username, password, clientAddress);
        }
        log.info("Staff member {} signed in", staffMember.id());
        return issue(staffMember, refreshToken.get());
    }

    /**
     * Keeps a staff member signed in, with their current role and Clinic. Fails with
     * {@link SignInService#invalidRefreshToken} when there is no refresh token, it does not work, or the staff member
     * is deactivated.
     */
    public IssuedTokens refresh(@Nullable String refreshToken) {
        var refreshed = signIns.refresh(App.WEB, refreshToken).orElseThrow(SignInService::invalidRefreshToken);
        var staffMember = staff.findActive(refreshed.personId()).orElseThrow(SignInService::invalidRefreshToken);
        return issue(staffMember, refreshed.refreshToken());
    }

    /** Signs a staff member out of the device with this refresh token, if there is one and it is known. */
    public void signOut(@Nullable String refreshToken) {
        signIns.signOut(App.WEB, refreshToken);
    }

    private IssuedTokens issue(ActiveStaffMember staffMember, String refreshToken) {
        var actor = new Actor(staffMember.id(), staffMember.role(), staffMember.clinicId());
        return new IssuedTokens(accessTokens.issue(actor), refreshToken);
    }
}
