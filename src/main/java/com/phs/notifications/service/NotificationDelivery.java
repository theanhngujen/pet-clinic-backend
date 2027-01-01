package com.phs.notifications.service;

import com.phs.notifications.entity.Language;
import com.phs.notifications.entity.NotificationKind;
import com.phs.notifications.entity.SentNotification;
import com.phs.notifications.push.PushFailedException;
import com.phs.notifications.push.PushMessage;
import com.phs.notifications.push.PushSender;
import com.phs.notifications.repository.DeviceRepository;
import com.phs.notifications.repository.SentNotificationRepository;
import java.time.Clock;
import java.util.UUID;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends a Customer each notification once, on the connection pool of the repositories and transaction manager it is
 * given: the reminder jobs run on the jobs pool and the listeners of domain events on the application pool. No
 * transaction is open while Firebase is asked, which may take long when it is unavailable, so the caller opens none.
 */
class NotificationDelivery {

    private static final Logger log = LoggerFactory.getLogger(NotificationDelivery.class);

    private final DeviceRepository devices;
    private final SentNotificationRepository sentNotifications;
    private final TransactionTemplate transaction;
    private final PushSender pushSender;
    private final Clock clock;

    NotificationDelivery(
            DeviceRepository devices,
            SentNotificationRepository sentNotifications,
            PlatformTransactionManager transactionManager,
            PushSender pushSender,
            Clock clock) {
        this.devices = devices;
        this.sentNotifications = sentNotifications;
        this.transaction = new TransactionTemplate(transactionManager);
        this.pushSender = pushSender;
        this.clock = clock;
    }

    /**
     * Notifies this Customer of the Appointment, Invoice or Vaccination with the id {@code subjectId}, in the language
     * of their app. Does nothing when they were notified of it before or have no device, and removes a device that
     * notifications no longer reach. Fails with {@link PushFailedException} when a later attempt may work.
     *
     * <p>It is recorded once Firebase took it, so a stop of the application in between sends it again rather than
     * never.
     */
    void sendOnce(NotificationKind kind, UUID subjectId, UUID customerId, Function<Language, PushMessage> text) {
        var device = transaction
                .execute(_ -> devices.findByCustomerId(customerId)
                        .filter(_ -> !sentNotifications.existsByKindAndSubjectId(kind, subjectId)))
                .orElse(null);
        if (device == null) {
            return;
        }
        if (pushSender.send(device.pushToken(), text.apply(device.language()))) {
            transaction.executeWithoutResult(
                    _ -> sentNotifications.save(new SentNotification(kind, subjectId, customerId, clock.instant())));
            log.info("Sent {} about {} to Customer {}", kind, subjectId, customerId);
        } else {
            transaction.executeWithoutResult(_ -> devices.deleteWithPushToken(device.pushToken()));
            log.info("Removed Device {}, which notifications no longer reach", device.id());
        }
    }
}
