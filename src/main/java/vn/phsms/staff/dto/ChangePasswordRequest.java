package vn.phsms.staff.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The new password a staff member chooses for themselves, with the one they have now to show that it is them. */
public record ChangePasswordRequest(
        @NotBlank String currentPassword,

        @NotBlank @Size(min = StaffPassword.MINIMUM_LENGTH, max = StaffPassword.MAXIMUM_LENGTH)
        String newPassword) {}
