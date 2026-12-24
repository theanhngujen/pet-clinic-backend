package vn.phsms.auth.service;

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

    StaffSignIn(StaffFacade staff, SignInService signIns, AccessTokens accessTokens) {
        this.staff = staff;
        this.signIns = signIns;
        this.accessTokens = accessTokens;
    }

    /** Signs a staff member in. A wrong username and a wrong password give the same invalid-credentials error. */
    public IssuedTokens signIn(String username, String password) {
        var staffMember = staff.authenticate(username, password)
                .orElseThrow(() -> new DomainException(
                        "invalid-credentials", HttpStatus.UNAUTHORIZED, "The username or password is incorrect"));
        log.info("Staff member {} signed in", staffMember.id());
        return issue(staffMember, signIns.start(App.WEB, staffMember.id()));
    }

    /**
     * Keeps a staff member signed in, with their current role and Clinic. Fails with invalid-refresh-token when there
     * is no refresh token, it does not work, or the staff member is deactivated.
     */
    public IssuedTokens refresh(@Nullable String refreshToken) {
        var refreshed = signIns.refresh(App.WEB, refreshToken).orElseThrow(SignInService::invalidRefreshToken);
        var staffMember = staff.findActive(refreshed.personId()).orElseThrow(SignInService::invalidRefreshToken);
        return issue(staffMember, refreshed.refreshToken());
    }

    private IssuedTokens issue(ActiveStaffMember staffMember, String refreshToken) {
        var actor = new Actor(staffMember.id(), staffMember.role(), staffMember.clinicId());
        return new IssuedTokens(accessTokens.issue(actor), refreshToken);
    }
}
