package vn.phsms.scheduling.controller;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.scheduling.dto.BookAppointmentAtClinicRequest;
import vn.phsms.scheduling.dto.ClinicAppointmentResponse;
import vn.phsms.scheduling.dto.TimeSlotAppointmentsResponse;
import vn.phsms.scheduling.entity.TimeSlot;
import vn.phsms.scheduling.service.AppointmentService;
import vn.phsms.shared.CurrentActor;

/** The Appointments of one Clinic, as its own staff reach them and Admins read them. */
@RestController
@RequestMapping("/api/v1/clinics/{id}/appointments")
class ClinicAppointmentController {

    private final AppointmentService appointments;
    private final CurrentActor currentActor;

    ClinicAppointmentController(AppointmentService appointments, CurrentActor currentActor) {
        this.appointments = appointments;
        this.currentActor = currentActor;
    }

    /**
     * Books for a Customer who phones in, with or without a Customer Account, by the same rules as in the app, also of
     * a Service Category that only staff book.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    ClinicAppointmentResponse book(@PathVariable UUID id, @Valid @RequestBody BookAppointmentAtClinicRequest request) {
        return ClinicAppointmentResponse.of(appointments.bookAtClinic(
                currentActor.get(),
                request.petId(),
                id,
                request.serviceCategoryId(),
                new TimeSlot(request.startsAt()),
                request.note()));
    }

    /**
     * The Clinic's daily schedule: the Appointments of this date in every state, grouped by Time Slot, earliest first.
     * A Time Slot without Appointments is left out.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF', 'VETERINARIAN')")
    List<TimeSlotAppointmentsResponse> dailySchedule(@PathVariable UUID id, @RequestParam LocalDate date) {
        return TimeSlotAppointmentsResponse.groupsOf(appointments.onDateAtClinic(currentActor.get(), id, date));
    }
}
