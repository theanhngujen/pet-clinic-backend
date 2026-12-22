package vn.phsms.notifications.service;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import vn.phsms.notifications.entity.Language;
import vn.phsms.notifications.entity.NotificationKind;
import vn.phsms.notifications.push.PushFailedException;
import vn.phsms.notifications.push.PushMessage;
import vn.phsms.notifications.push.PushSender;
import vn.phsms.notifications.repository.DeviceRepository;
import vn.phsms.notifications.repository.SentNotificationRepository;
import vn.phsms.shared.JobsDatabase;

/** Sends the reminders of one run of a reminder job, on the jobs connection pool. */
@Component
class ReminderDelivery {

    private static final Logger log = LoggerFactory.getLogger(ReminderDelivery.class);

    /** What to remind of is read once per run, so a longer run would send more reminders that are outdated. */
    private static final Duration LONGEST_RUN = Duration.ofMinutes(1);

    private final NotificationDelivery notifications;
    private final Clock clock;

    ReminderDelivery(
            @JobsDatabase JpaRepositoryFactory repositories,
            @JobsDatabase PlatformTransactionManager transactionManager,
            PushSender pushSender,
            Clock clock) {
        this.notifications = new NotificationDelivery(
                repositories.getRepository(DeviceRepository.class),
                repositories.getRepository(SentNotificationRepository.class),
                transactionManager,
                pushSender,
                clock);
        this.clock = clock;
    }

    /** A reminder of the Appointment or Vaccination with the id {@code subjectId}, for this Customer. */
    record Reminder(NotificationKind kind, UUID subjectId, UUID customerId, Function<Language, PushMessage> text) {}

    /**
     * Sends each of these reminders that was not sent before, in this order. One that fails is left to the next run and
     * holds up no other, and so are those that remain when the run takes long.
     */
    void sendEach(List<Reminder> reminders) {
        var end = clock.instant().plus(LONGEST_RUN);
        for (var reminder : reminders) {
            if (clock.instant().isAfter(end)) {
                log.warn("Sending reminders takes long; the next run goes on");
                return;
            }
            send(reminder);
        }
    }

    private void send(Reminder reminder) {
        try {
            notifications.sendOnce(reminder.kind(), reminder.subjectId(), reminder.customerId(), reminder.text());
        } catch (PushFailedException e) {
            log.warn("Could not send {} about {}; the next run tries again", reminder.kind(), reminder.subjectId(), e);
        }
    }
}
