package vn.phsms.staff.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import vn.phsms.shared.Role;

/**
 * The account an Admin creates for a Veterinarian or Customer Service Staff member: a username, an initial password,
 * and the one Clinic they belong to.
 */
public record CreateStaffMemberRequest(
        @NotBlank @Size(max = 64) String username,

        @NotBlank @Size(min = StaffPassword.MINIMUM_LENGTH, max = StaffPassword.MAXIMUM_LENGTH)
        String password,

        @NotNull Role role,
        @NotNull UUID clinicId) {}
