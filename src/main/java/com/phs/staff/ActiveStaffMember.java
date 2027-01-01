package com.phs.staff;

import com.phs.shared.Role;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A staff member who may act: their role, and their Clinic ({@code clinicId} is null for an Admin). The {@code version}
 * grows with every change of them, a new password included.
 */
public record ActiveStaffMember(
        UUID id, Role role, @Nullable UUID clinicId, long version) {}
