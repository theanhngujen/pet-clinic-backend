package com.phs.auth.service;

import com.phs.staff.StaffMemberDeactivated;
import com.phs.staff.StaffPasswordReset;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Revokes the Sign-Ins of a staff member after their password was replaced or they were deactivated. */
@Component
class StaffSignInRevoker {

    private final SignInService signIns;

    StaffSignInRevoker(SignInService signIns) {
        this.signIns = signIns;
    }

    /** Leaves the Sign-Ins that began after the reset alive, however late or often the event arrives. */
    @ApplicationModuleListener
    void on(StaffPasswordReset event) {
        signIns.revokeStartedBefore(event.staffMemberId(), event.resetAt());
    }

    @ApplicationModuleListener
    void on(StaffMemberDeactivated event) {
        signIns.revokeAll(event.staffMemberId());
    }
}
