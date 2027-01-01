package com.phs.scheduling;

import com.phs.scheduling.service.AppointmentService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;

/** What other modules may ask of the scheduling module. */
@Service
public class SchedulingFacade {

    private final AppointmentService appointments;

    SchedulingFacade(AppointmentService appointments) {
        this.appointments = appointments;
    }

    /** The Appointments of every Clinic on this date that are still Booked, earliest first. */
    public List<BookedAppointment> bookedAppointmentsOn(LocalDate date) {
        return appointments.bookedOn(date).stream()
                .map(appointment -> new BookedAppointment(
                        appointment.id(),
                        appointment.customerId(),
                        appointment.petId(),
                        appointment.clinicId(),
                        appointment.timeSlot().startsAt()))
                .toList();
    }
}
