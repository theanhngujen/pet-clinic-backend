package vn.phsms.billing.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import vn.phsms.billing.payos.PayOsClient;

/**
 * Cancels Payment Links at PayOS once the change that cancelled them is saved. While PayOS is unavailable the event is
 * published again every minute, so Invoices can be edited and paid in cash all the same.
 */
@Component
class PaymentLinkCanceller {

    private static final Logger log = LoggerFactory.getLogger(PaymentLinkCanceller.class);

    private final PayOsClient payOs;

    PaymentLinkCanceller(PayOsClient payOs) {
        this.payOs = payOs;
    }

    /** Without a transaction, which would keep a database connection while PayOS is asked. */
    @ApplicationModuleListener(propagation = Propagation.NOT_SUPPORTED)
    void on(PaymentLinkCancelled event) {
        payOs.cancel(event.orderCode());
        log.info("Cancelled Payment Link {} at PayOS", event.orderCode());
    }
}
