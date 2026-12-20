package vn.phsms.scheduling.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.scheduling.entity.AppointmentState;
import vn.phsms.scheduling.service.NamedAppointment;

/**
 * An Appointment as the staff of its Clinic see it, with the current names of its Customer, Pet and Service Category.
 * {@code customerName} is null for a Customer who signed up in the app and has not given it yet.
 * {@code startsAt} is the start of its Time Slot, local time in Asia/Ho_Chi_Minh. {@code cancellationReason} is set
 * only when Customer Service Staff cancelled it.
 */
public record ClinicAppointmentResponse(
        UUID id,
        AppointmentState state,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime startsAt,
        UUID customerId,
        @Nullable String customerName,
        UUID petId,
        String petName,
        UUID serviceCategoryId,
        String serviceCategoryName,
        @Nullable String note,
        @Nullable String cancellationReason) {

    public static ClinicAppointmentResponse of(NamedAppointment named) {
        var appointment = named.appointment();
        return new ClinicAppointmentResponse(
                appointment.id(),
                appointment.state(),
                appointment.timeSlot().startsAt(),
                appointment.customerId(),
                named.customerName(),
                appointment.petId(),
                named.petName(),
                appointment.serviceCategoryId(),
                named.serviceCategoryName(),
                appointment.note().orElse(null),
                appointment.cancellationReason().orElse(null));
    }
}
