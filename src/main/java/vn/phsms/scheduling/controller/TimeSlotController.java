package vn.phsms.scheduling.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.scheduling.dto.TimeSlotResponse;
import vn.phsms.scheduling.service.TimeSlotService;
import vn.phsms.shared.CurrentActor;

/** The Time Slots a Clinic offers: for Customers, only of Service Categories they can book. */
@RestController
@RequestMapping("/api/v1/clinics/{id}/time-slots")
class TimeSlotController {

    private final TimeSlotService timeSlots;
    private final CurrentActor currentActor;

    TimeSlotController(TimeSlotService timeSlots, CurrentActor currentActor) {
        this.timeSlots = timeSlots;
        this.currentActor = currentActor;
    }

    /**
     * The Time Slots offered for the Service Category on this date, earliest first; empty when there are none. Refuses
     * a Customer a Service Category that only staff book.
     */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    List<TimeSlotResponse> list(
            @PathVariable UUID id, @RequestParam LocalDate date, @RequestParam UUID serviceCategoryId) {
        return timeSlots.offered(currentActor.get(), id, serviceCategoryId, date).stream()
                .map(TimeSlotResponse::of)
                .toList();
    }
}
