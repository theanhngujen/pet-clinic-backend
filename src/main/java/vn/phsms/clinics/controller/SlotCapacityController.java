package vn.phsms.clinics.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.clinics.dto.SetSlotCapacitiesRequest;
import vn.phsms.clinics.dto.SlotCapacitiesResponse;
import vn.phsms.clinics.service.ClinicService;

/** A Clinic's Slot Capacity per Service Category: every staff member may read it; only Admins may set it. */
@RestController
@RequestMapping("/api/v1/clinics/{id}/slot-capacities")
class SlotCapacityController {

    private final ClinicService clinics;

    SlotCapacityController(ClinicService clinics) {
        this.clinics = clinics;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    SlotCapacitiesResponse get(@PathVariable UUID id) {
        return SlotCapacitiesResponse.of(clinics.getWithSlotCapacities(id));
    }

    /** Replaces the Slot Capacity of every Service Category; the ones left out cannot be booked at the Clinic. */
    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    SlotCapacitiesResponse set(@PathVariable UUID id, @Valid @RequestBody SetSlotCapacitiesRequest request) {
        return SlotCapacitiesResponse.of(clinics.setSlotCapacities(id, request.toSlotCapacities(), request.version()));
    }
}
