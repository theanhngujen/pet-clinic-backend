package vn.phsms.notifications.service;

import java.time.Clock;
import java.util.UUID;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.phsms.notifications.entity.Language;
import vn.phsms.notifications.entity.NotificationKind;
import vn.phsms.notifications.entity.SentNotification;
import vn.phsms.notifications.push.PushFailedException;
import vn.phsms.notifications.push.PushMessage;
import vn.phsms.notifications.push.PushSender;
import vn.phsms.notifications.repository.DeviceRepository;
import vn.phsms.notifications.repository.SentNotificationRepository;

/**
 * Sends a Customer each notification once, on the connection pool of the repositories it is given: the reminder job
 * runs on the jobs pool and the listeners of domain events on the application pool. The caller opens the transaction.
 */
class NotificationDelivery {

    private static final Logger log = LoggerFactory.getLogger(NotificationDelivery.class);

    private final DeviceRepository devices;
    private final SentNotificationRepository sentNotifications;
    private final PushSender pushSender;
    private final Clock clock;

    NotificationDelivery(
            DeviceRepository devices,
            SentNotificationRepository sentNotifications,
            PushSender pushSender,
            Clock clock) {
        this.devices = devices;
        this.sentNotifications = sentNotifications;
        this.pushSender = pushSender;
        this.clock = clock;
    }

    /**
     * Notifies this Customer of the Appointment or Invoice with the id {@code subjectId}, in the language of their app.
     * Does nothing when they were notified of it before or have no device, and removes a device that notifications no
     * longer reach. Fails with {@link PushFailedException} when a later attempt may work.
     */
    void sendOnce(NotificationKind kind, UUID subjectId, UUID customerId, Function<Language, PushMessage> text) {
        var device = devices.findByCustomerId(customerId);
        if (device.isEmpty() || sentNotifications.existsByKindAndSubjectId(kind, subjectId)) {
            return;
        }
        // Flushed before it is sent, so of two deliveries at once the database refuses the second one. When sending
        // fails, the record is rolled back and the notification is sent on a later attempt.
        sentNotifications.saveAndFlush(new SentNotification(kind, subjectId, customerId, clock.instant()));
        var pushToken = device.get().pushToken();
        if (pushSender.send(pushToken, text.apply(device.get().language()))) {
            log.info("Sent {} about {} to Customer {}", kind, subjectId, customerId);
        } else {
            devices.deleteWithPushToken(pushToken);
            log.info(
                    "Removed Device {}, which notifications no longer reach",
                    device.get().id());
        }
    }
}
