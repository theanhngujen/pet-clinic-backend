package vn.phsms.scheduling.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;
import vn.phsms.scheduling.service.NamedAppointment;

/**
 * The Appointments of one Time Slot in a Clinic's daily schedule. {@code startsAt} is the start of the Time Slot, local
 * time in Asia/Ho_Chi_Minh.
 */
public record TimeSlotAppointmentsResponse(
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime startsAt,
        List<ClinicAppointmentResponse> appointments) {

    /** One group for each Time Slot that has an Appointment, keeping the order the Appointments come in. */
    public static List<TimeSlotAppointmentsResponse> groupsOf(List<NamedAppointment> appointments) {
        return appointments.stream()
                .map(ClinicAppointmentResponse::of)
                .collect(Collectors.groupingBy(
                        ClinicAppointmentResponse::startsAt, LinkedHashMap::new, Collectors.toList()))
                .entrySet()
                .stream()
                .map(group -> new TimeSlotAppointmentsResponse(group.getKey(), group.getValue()))
                .toList();
    }
}
