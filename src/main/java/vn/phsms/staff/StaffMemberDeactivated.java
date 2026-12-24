package vn.phsms.staff;

import java.util.UUID;

/** An Admin deactivated a staff member, who is never active again. */
public record StaffMemberDeactivated(UUID staffMemberId) {}
