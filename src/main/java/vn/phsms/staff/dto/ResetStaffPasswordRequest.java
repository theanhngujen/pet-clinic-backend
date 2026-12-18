package vn.phsms.staff.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The new password an Admin sets for a staff member; the old one stops working. */
public record ResetStaffPasswordRequest(
        @NotBlank @Size(min = StaffPassword.MINIMUM_LENGTH, max = StaffPassword.MAXIMUM_LENGTH)
        String password) {}
