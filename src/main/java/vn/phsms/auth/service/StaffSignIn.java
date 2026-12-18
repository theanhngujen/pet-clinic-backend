package vn.phsms.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vn.phsms.auth.dto.AccessTokenResponse;
import vn.phsms.shared.Actor;
import vn.phsms.shared.DomainException;
import vn.phsms.staff.StaffFacade;

@Service
public class StaffSignIn {

    private static final Logger log = LoggerFactory.getLogger(StaffSignIn.class);

    private final StaffFacade staff;
    private final AccessTokens accessTokens;

    StaffSignIn(StaffFacade staff, AccessTokens accessTokens) {
        this.staff = staff;
        this.accessTokens = accessTokens;
    }

    /** Signs a staff member in. A wrong username and a wrong password give the same invalid-credentials error. */
    public AccessTokenResponse signIn(String username, String password) {
        var staffMember = staff.authenticate(username, password)
                .orElseThrow(() -> new DomainException(
                        "invalid-credentials", HttpStatus.UNAUTHORIZED, "The username or password is incorrect"));
        log.info("Staff member {} signed in", staffMember.id());
        return accessTokens.issue(new Actor(staffMember.id(), staffMember.role(), staffMember.clinicId()));
    }
}
