package vn.phsms.staff.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * The Clinic a staff member moves to, with the {@code version} of the staff member the Admin last read: a move based on
 * an older version is refused with concurrent-modification.
 */
public record MoveStaffMemberRequest(
        @NotNull UUID clinicId, @NotNull Long version) {}
