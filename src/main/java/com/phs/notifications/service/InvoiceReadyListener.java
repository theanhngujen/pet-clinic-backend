package com.phs.notifications.service;

import com.phs.billing.InvoiceIssued;
import com.phs.clinics.ClinicsFacade;
import com.phs.customers.CustomersFacade;
import com.phs.notifications.entity.NotificationKind;
import com.phs.notifications.push.PushSender;
import com.phs.notifications.repository.DeviceRepository;
import com.phs.notifications.repository.SentNotificationRepository;
import java.time.Clock;
import java.util.List;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;

/**
 * Tells the Customer that the Invoice of their Pet's Visit is ready. It listens to {@link InvoiceIssued} rather than to
 * the completion of the Visit, which comes before the Invoice can be read.
 */
@Component
class InvoiceReadyListener {

    private final CustomersFacade customers;
    private final ClinicsFacade clinics;
    private final NotificationDelivery notifications;

    InvoiceReadyListener(
            CustomersFacade customers,
            ClinicsFacade clinics,
            DeviceRepository devices,
            SentNotificationRepository sentNotifications,
            PlatformTransactionManager transactionManager,
            PushSender pushSender,
            Clock clock) {
        this.customers = customers;
        this.clinics = clinics;
        this.notifications =
                new NotificationDelivery(devices, sentNotifications, transactionManager, pushSender, clock);
    }

    /** Without a transaction of its own, which would keep a connection of the application pool while it is sent. */
    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    void on(InvoiceIssued event) {
        var petName = customers.petNames(List.of(event.petId())).get(event.petId());
        var clinicName = clinics.clinicNames(List.of(event.clinicId())).get(event.clinicId());
        notifications.sendOnce(
                NotificationKind.INVOICE_READY,
                event.invoiceId(),
                event.customerId(),
                language -> NotificationText.invoiceReady(language, petName, clinicName));
    }
}
