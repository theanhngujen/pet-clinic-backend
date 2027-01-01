package com.phs.scheduling.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.phs.scheduling.entity.AppointmentState;
import com.phs.scheduling.service.NamedAppointment;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * An Appointment as its Customer sees it, with the current names of its Pet, Clinic and Service Category.
 * {@code startsAt} is the start of its Time Slot, local time in Asia/Ho_Chi_Minh.
 */
public record AppointmentResponse(
        UUID id,
        AppointmentState state,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime startsAt,
        UUID petId,
        String petName,
        UUID clinicId,
        String clinicName,
        UUID serviceCategoryId,
        String serviceCategoryName,
        @Nullable String note) {

    public static AppointmentResponse of(NamedAppointment named) {
        var appointment = named.appointment();
        return new AppointmentResponse(
                appointment.id(),
                appointment.state(),
                appointment.timeSlot().startsAt(),
                appointment.petId(),
                named.petName(),
                appointment.clinicId(),
                named.clinicName(),
                appointment.serviceCategoryId(),
                named.serviceCategoryName(),
                appointment.note().orElse(null));
    }
}
