package vn.phsms.scheduling.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
import vn.phsms.scheduling.dto.AppointmentResponse;
import vn.phsms.scheduling.dto.BookAppointmentRequest;
import vn.phsms.scheduling.dto.PastAppointmentsResponse;
import vn.phsms.scheduling.entity.TimeSlot;
import vn.phsms.scheduling.service.AppointmentService;
import vn.phsms.shared.CurrentActor;

/** The signed-in Customer's own Appointments. */
@RestController
@RequestMapping("/api/v1/customers/me/appointments")
class OwnAppointmentController {

    /** Far beyond any Customer's last page, and low enough that the rows to skip still fit in an int. */
    private static final int MAX_PAGE = 1_000_000;

    private final AppointmentService appointments;
    private final CurrentActor currentActor;

    OwnAppointmentController(AppointmentService appointments, CurrentActor currentActor) {
        this.appointments = appointments;
        this.currentActor = currentActor;
    }

    /** Books the Appointment at once: it needs no confirmation by the Clinic. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    AppointmentResponse book(@Valid @RequestBody BookAppointmentRequest request) {
        return AppointmentResponse.of(appointments.bookOwn(
                currentActor.get().id(),
                request.petId(),
                request.clinicId(),
                request.serviceCategoryId(),
                new TimeSlot(request.startsAt()),
                request.note()));
    }

    /** Allowed up to 2 hours before the Time Slot; after that the Customer has to call the Clinic. */
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('CUSTOMER')")
    AppointmentResponse cancel(@PathVariable UUID id) {
        return AppointmentResponse.of(appointments.cancelOwn(currentActor.get().id(), id));
    }

    /** Every Appointment whose Time Slot has not started, earliest first, whatever its state. */
    @GetMapping("/upcoming")
    @PreAuthorize("hasRole('CUSTOMER')")
    List<AppointmentResponse> upcoming() {
        return appointments.upcomingOwn(currentActor.get().id()).stream()
                .map(AppointmentResponse::of)
                .toList();
    }

    /** The Appointments whose Time Slot has started, latest first, 20 per page; {@code page} counts from zero. */
    @GetMapping("/past")
    @PreAuthorize("hasRole('CUSTOMER')")
    PastAppointmentsResponse past(@RequestParam(defaultValue = "0") @Min(0) @Max(MAX_PAGE) int page) {
        return PastAppointmentsResponse.of(
                appointments.pastOwn(currentActor.get().id(), page));
    }
}
