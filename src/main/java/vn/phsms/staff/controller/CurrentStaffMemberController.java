package vn.phsms.staff.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.shared.CurrentActor;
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
    StaffMemberResponse currentStaffMember() {
        return staff.findById(currentActor.get().id())
                .map(StaffMemberResponse::of)
                .orElseThrow(() ->
                        new AuthenticationCredentialsNotFoundException("The signed-in staff member does not exist"));
    }
}
