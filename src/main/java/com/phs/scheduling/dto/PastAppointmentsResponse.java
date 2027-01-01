package com.phs.scheduling.dto;

import com.phs.scheduling.service.NamedAppointment;
import java.util.List;
import org.springframework.data.domain.Page;

/** One page of a Customer's past Appointments, latest first. {@code page} counts from zero. */
public record PastAppointmentsResponse(List<AppointmentResponse> appointments, int page, int totalPages) {

    public static PastAppointmentsResponse of(Page<NamedAppointment> page) {
        return new PastAppointmentsResponse(
                page.stream().map(AppointmentResponse::of).toList(), page.getNumber(), page.getTotalPages());
    }
}
