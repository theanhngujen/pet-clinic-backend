package vn.phsms.staff;

import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.shared.Role;

/**
 * A staff member who may act: their role, and their Clinic ({@code clinicId} is null for an Admin). The {@code version}
 * grows with every change of them, a new password included.
 */
public record ActiveStaffMember(
        UUID id, Role role, @Nullable UUID clinicId, long version) {}
