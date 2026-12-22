package vn.phsms.notifications.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.notifications.entity.NotificationKind;
import vn.phsms.notifications.push.PushFailedException;
import vn.phsms.notifications.push.PushSender;
import vn.phsms.notifications.repository.DeviceRepository;
import vn.phsms.notifications.repository.SentNotificationRepository;
import vn.phsms.scheduling.BookedAppointment;
import vn.phsms.scheduling.SchedulingFacade;
import vn.phsms.shared.ClinicTime;
import vn.phsms.shared.JobsDatabase;

/**
 * Reminds Customers from 19:00 in Vietnam until midnight, every minute, of the Appointments of the next day that are
 * still Booked. One that is booked during the evening is therefore reminded of too.
 */
@Component
class AppointmentReminderJob {

    private static final Logger log = LoggerFactory.getLogger(AppointmentReminderJob.class);

    /** When the reminders of an evening start, in local time in Vietnam. */
    private static final LocalTime EVENING = LocalTime.of(19, 0);

    /** Appointments are read once per run, so a longer run would remind of more that were cancelled meanwhile. */
    private static final Duration LONGEST_RUN = Duration.ofMinutes(1);

    private final SchedulingFacade scheduling;
    private final CustomersFacade customers;
    private final ClinicsFacade clinics;
    private final NotificationDelivery notifications;
    private final Clock clock;

    AppointmentReminderJob(
            SchedulingFacade scheduling,
            CustomersFacade customers,
            ClinicsFacade clinics,
            @JobsDatabase JpaRepositoryFactory repositories,
            @JobsDatabase PlatformTransactionManager transactionManager,
            PushSender pushSender,
            Clock clock) {
        this.scheduling = scheduling;
        this.customers = customers;
        this.clinics = clinics;
        this.notifications = new NotificationDelivery(
                repositories.getRepository(DeviceRepository.class),
                repositories.getRepository(SentNotificationRepository.class),
                transactionManager,
                pushSender,
                clock);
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
        var end = clock.instant().plus(LONGEST_RUN);
        for (var appointment : appointments) {
            if (clock.instant().isAfter(end)) {
                log.warn("Reminding of Appointments takes long; the next run goes on");
                return;
            }
            var petName = activePetNames.get(appointment.petId());
            if (petName == null) {
                continue;
            }
            remindOf(appointment, petName, clinicNames.get(appointment.clinicId()));
        }
    }

    /** A reminder that fails is sent by the next run and holds up no other. */
    private void remindOf(BookedAppointment appointment, String petName, String clinicName) {
        try {
            notifications.sendOnce(
                    NotificationKind.APPOINTMENT_REMINDER,
                    appointment.id(),
                    appointment.customerId(),
                    language -> NotificationText.appointmentReminder(
                            language, petName, clinicName, appointment.startsAt()));
        } catch (PushFailedException e) {
            log.warn("Could not remind of Appointment {}; the next run tries again", appointment.id(), e);
        }
    }
}
