package vn.phsms.notifications.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.notifications.entity.NotificationKind;
import vn.phsms.notifications.service.ReminderDelivery.Reminder;
import vn.phsms.shared.ClinicTime;
import vn.phsms.visits.DueVaccination;
import vn.phsms.visits.VisitsFacade;

/**
 * Reminds Customers three days before a Next Due Date of their Pet, from 09:00 in Vietnam until midnight, every minute.
 * A reminder that could not be sent that day, such as to a Customer who registers a device later, is sent on one of the
 * days up to the Next Due Date: registering takes them off the list of Customers whom staff phone.
 */
@Component
class VaccinationReminderJob {

    private static final int DAYS_BEFORE = 3;

    /** When the reminders of a day start, in local time in Vietnam: none wakes a Customer at night. */
    private static final LocalTime MORNING = LocalTime.of(9, 0);

    private final VisitsFacade visits;
    private final CustomersFacade customers;
    private final ReminderDelivery reminders;
    private final Clock clock;

    VaccinationReminderJob(VisitsFacade visits, CustomersFacade customers, ReminderDelivery reminders, Clock clock) {
        this.visits = visits;
        this.customers = customers;
        this.reminders = reminders;
        this.clock = clock.withZone(ClinicTime.ZONE);
    }

    @Scheduled(initialDelayString = "${phsms.jobs.initial-delay}", fixedRateString = "PT1M")
    @SchedulerLock(name = "remind-of-vaccinations")
    void remind() {
        var now = LocalDateTime.now(clock);
        if (now.toLocalTime().isBefore(MORNING)) {
            return;
        }
        var today = now.toLocalDate();
        var due = visits.vaccinationsDue(today, today.plusDays(DAYS_BEFORE));
        var activePetNames =
                customers.activePetNames(due.stream().map(DueVaccination::petId).toList());
        reminders.sendEach(due.stream()
                .filter(vaccination -> activePetNames.containsKey(vaccination.petId()))
                .map(vaccination -> reminderOf(vaccination, activePetNames.get(vaccination.petId())))
                .toList());
    }

    private static Reminder reminderOf(DueVaccination vaccination, String petName) {
        return new Reminder(
                NotificationKind.VACCINATION_REMINDER,
                vaccination.id(),
                vaccination.customerId(),
                language -> NotificationText.vaccinationReminder(
                        language, petName, vaccination.vaccineName(), vaccination.nextDueDate()));
    }
}
