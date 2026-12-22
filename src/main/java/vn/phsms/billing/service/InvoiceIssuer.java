package vn.phsms.billing.service;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import vn.phsms.visits.VisitCompleted;

/** Issues the Invoice of each completed Visit, right after the Visit is saved and in its own transaction. */
@Component
class InvoiceIssuer {

    private final InvoiceService invoices;

    InvoiceIssuer(InvoiceService invoices) {
        this.invoices = invoices;
    }

    @ApplicationModuleListener
    void on(VisitCompleted event) {
        invoices.issueFor(event.visitId());
    }
}
