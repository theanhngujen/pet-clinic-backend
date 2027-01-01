package com.phs.scheduling.dto;

import com.phs.scheduling.service.CheckedInAppointment;
import java.util.UUID;

/** The Appointment after its check-in, and the id of the Visit that started with it. */
public record CheckedInAppointmentResponse(UUID visitId, ClinicAppointmentResponse appointment) {

    public static CheckedInAppointmentResponse of(CheckedInAppointment checkedIn) {
        return new CheckedInAppointmentResponse(
                checkedIn.visitId(), ClinicAppointmentResponse.of(checkedIn.appointment()));
    }
}
