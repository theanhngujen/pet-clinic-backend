package vn.phsms.scheduling.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * An Appointment as a Customer books it. {@code startsAt}, such as {@code 2026-12-20T09:00}, names the Time Slot in
 * local time in Asia/Ho_Chi_Minh; one in UTC, ending in {@code Z}, is refused instead of read as local. The note is
 * optional and readable by the Customer and the staff of that Clinic.
 */
public record BookAppointmentRequest(
        @NotNull UUID petId,
        @NotNull UUID clinicId,
        @NotNull UUID serviceCategoryId,
        @NotNull @JsonFormat(lenient = OptBoolean.FALSE) LocalDateTime startsAt,
        @Size(max = 500) @Nullable String note) {}
