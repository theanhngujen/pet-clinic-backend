package vn.phsms.staff.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
import vn.phsms.staff.dto.ChangePasswordRequest;
import vn.phsms.staff.dto.StaffMemberResponse;
import vn.phsms.staff.service.StaffService;

@RestController
@RequestMapping("/api/v1/staff")
class CurrentStaffMemberController {

    private final StaffService staff;
    private final CurrentActor currentActor;

    CurrentStaffMemberController(StaffService staff, CurrentActor currentActor) {
        this.staff = staff;
        this.currentActor = currentActor;
    }

    /** The signed-in staff member: their role, and their Clinic when they have one. */
    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    StaffMemberResponse get() {
        return staff.findById(currentActor.get().id())
                .map(StaffMemberResponse::of)
                .orElseThrow(() ->
                        new AuthenticationCredentialsNotFoundException("The signed-in staff member does not exist"));
    }

    /** All their Sign-Ins end, this one too: they sign in again with the new password. */
    @PostMapping("/me/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    void changePassword(@Valid @RequestBody ChangePasswordRequest request, HttpServletRequest httpRequest) {
        staff.changePassword(
                currentActor.get().id(), request.currentPassword(), request.newPassword(), httpRequest.getRemoteAddr());
    }
}
