package com.phs.scheduling.controller;

import com.phs.scheduling.dto.CancelAppointmentRequest;
import com.phs.scheduling.dto.CheckInAppointmentRequest;
import com.phs.scheduling.dto.CheckedInAppointmentResponse;
import com.phs.scheduling.dto.ClinicAppointmentResponse;
import com.phs.scheduling.service.AppointmentService;
import com.phs.shared.CurrentActor;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** One Appointment, as the staff of its Clinic reach it. */
@RestController
@RequestMapping("/api/v1/appointments/{id}")
class AppointmentController {

    private final AppointmentService appointments;
    private final CurrentActor currentActor;

    AppointmentController(AppointmentService appointments, CurrentActor currentActor) {
        this.appointments = appointments;
        this.currentActor = currentActor;
    }

    /** The Pet arrived: starts its Visit with a Veterinarian of the Clinic. Allowed while the Appointment is Booked. */
    @PostMapping("/check-in")
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    CheckedInAppointmentResponse checkIn(@PathVariable UUID id, @Valid @RequestBody CheckInAppointmentRequest request) {
        return CheckedInAppointmentResponse.of(appointments.checkIn(currentActor.get(), id, request.veterinarianId()));
    }

    /** Allowed at any time while the Appointment is Booked, also when its Customer can no longer cancel it. */
    @PostMapping("/cancel")
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    ClinicAppointmentResponse cancel(@PathVariable UUID id, @Valid @RequestBody CancelAppointmentRequest request) {
        return ClinicAppointmentResponse.of(appointments.cancelAtClinic(currentActor.get(), id, request.reason()));
    }
}
