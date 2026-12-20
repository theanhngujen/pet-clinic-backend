package vn.phsms.scheduling.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * An Appointment as Customer Service Staff book it at their Clinic. {@code startsAt}, such as {@code 2026-12-20T09:00},
 * names the Time Slot in local time in Asia/Ho_Chi_Minh. The note is optional and, like one the Customer writes,
 * readable by the Customer and the staff of that Clinic.
 */
public record BookAppointmentAtClinicRequest(
        @NotNull UUID petId,
        @NotNull UUID serviceCategoryId,
        @NotNull LocalDateTime startsAt,
        @Size(max = 500) @Nullable String note) {}
