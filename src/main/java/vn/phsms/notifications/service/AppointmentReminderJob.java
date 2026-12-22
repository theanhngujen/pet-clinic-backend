package vn.phsms.notifications.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.notifications.entity.NotificationKind;
import vn.phsms.notifications.service.ReminderDelivery.Reminder;
import vn.phsms.scheduling.BookedAppointment;
import vn.phsms.scheduling.SchedulingFacade;
import vn.phsms.shared.ClinicTime;

/**
 * Reminds Customers from 19:00 in Vietnam until midnight, every minute, of the Appointments of the next day that are
 * still Booked. One that is booked during the evening is therefore reminded of too.
 */
@Component
class AppointmentReminderJob {

    /** When the reminders of an evening start, in local time in Vietnam. */
    private static final LocalTime EVENING = LocalTime.of(19, 0);

    private final SchedulingFacade scheduling;
    private final CustomersFacade customers;
    private final ClinicsFacade clinics;
    private final ReminderDelivery reminders;
    private final Clock clock;

    AppointmentReminderJob(
            SchedulingFacade scheduling,
            CustomersFacade customers,
            ClinicsFacade clinics,
            ReminderDelivery reminders,
            Clock clock) {
        this.scheduling = scheduling;
        this.customers = customers;
        this.clinics = clinics;
        this.reminders = reminders;
        this.clock = clock.withZone(ClinicTime.ZONE);
    }

    @Scheduled(initialDelayString = "${phsms.jobs.initial-delay}", fixedRateString = "PT1M")
    @SchedulerLock(name = "remind-of-appointments")
    void remind() {
        var now = LocalDateTime.now(clock);
        if (now.toLocalTime().isBefore(EVENING)) {
            return;
        }
        var appointments = scheduling.bookedAppointmentsOn(now.toLocalDate().plusDays(1));
        var activePetNames = customers.activePetNames(
                appointments.stream().map(BookedAppointment::petId).toList());
        var clinicNames = clinics.clinicNames(
                appointments.stream().map(BookedAppointment::clinicId).toList());
        reminders.sendEach(appointments.stream()
                .filter(appointment -> activePetNames.containsKey(appointment.petId()))
                .map(appointment -> reminderOf(
                        appointment, activePetNames.get(appointment.petId()), clinicNames.get(appointment.clinicId())))
                .toList());
    }

    private static Reminder reminderOf(BookedAppointment appointment, String petName, String clinicName) {
        return new Reminder(
                NotificationKind.APPOINTMENT_REMINDER,
                appointment.id(),
                appointment.customerId(),
                language ->
                        NotificationText.appointmentReminder(language, petName, clinicName, appointment.startsAt()));
    }
}
