package vn.phsms.scheduling.service;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import vn.phsms.visits.VisitCompleted;

/** Completes the Appointment of each completed Visit, right after the Visit is saved and in its own transaction. */
@Component
class VisitCompletedListener {

    private final AppointmentService appointments;

    VisitCompletedListener(AppointmentService appointments) {
        this.appointments = appointments;
    }

    @ApplicationModuleListener
    void on(VisitCompleted event) {
        if (event.appointmentId() != null) {
            appointments.completeAfterVisit(event.appointmentId());
        }
    }
}
