package vn.phsms.staff.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import vn.phsms.staff.dto.CreateStaffMemberRequest;
import vn.phsms.staff.dto.MoveStaffMemberRequest;
import vn.phsms.staff.dto.ResetStaffPasswordRequest;
import vn.phsms.staff.dto.StaffMemberResponse;
import vn.phsms.staff.service.StaffService;

/** Veterinarian and Customer Service Staff accounts, which only Admins manage. */
@RestController
@RequestMapping("/api/v1/staff")
class StaffMemberController {

    private final StaffService staff;

    StaffMemberController(StaffService staff) {
        this.staff = staff;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    ResponseEntity<StaffMemberResponse> create(@Valid @RequestBody CreateStaffMemberRequest request) {
        var staffMember = staff.create(request.username(), request.password(), request.role(), request.clinicId());
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(staffMember.id())
                .toUri();
        return ResponseEntity.created(location).body(StaffMemberResponse.of(staffMember));
    }

    /** Every staff member, Admins included, active or not, ordered by username. */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    List<StaffMemberResponse> list() {
        return staff.list().stream().map(StaffMemberResponse::of).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    StaffMemberResponse get(@PathVariable UUID id) {
        return StaffMemberResponse.of(staff.get(id));
    }

    /** The staff member works at the new Clinic from their next request on. */
    @PostMapping("/{id}/move")
    @PreAuthorize("hasRole('ADMIN')")
    StaffMemberResponse move(@PathVariable UUID id, @Valid @RequestBody MoveStaffMemberRequest request) {
        return StaffMemberResponse.of(staff.move(id, request.clinicId(), request.version()));
    }

    /** The staff member stays on record, flagged inactive; they can no longer sign in and their tokens stop working. */
    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    StaffMemberResponse deactivate(@PathVariable UUID id) {
        return StaffMemberResponse.of(staff.deactivate(id));
    }

    @PostMapping("/{id}/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    void resetPassword(@PathVariable UUID id, @Valid @RequestBody ResetStaffPasswordRequest request) {
        staff.resetPassword(id, request.password());
    }
}
