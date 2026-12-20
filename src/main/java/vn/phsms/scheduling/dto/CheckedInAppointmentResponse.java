package vn.phsms.scheduling.dto;

import java.util.UUID;
import vn.phsms.scheduling.service.CheckedInAppointment;

/** The Appointment after its check-in, and the id of the Visit that started with it. */
public record CheckedInAppointmentResponse(UUID visitId, ClinicAppointmentResponse appointment) {

    public static CheckedInAppointmentResponse of(CheckedInAppointment checkedIn) {
        return new CheckedInAppointmentResponse(
                checkedIn.visitId(), ClinicAppointmentResponse.of(checkedIn.appointment()));
    }
}
