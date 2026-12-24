package vn.phsms.billing.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.billing.dto.InvoiceResponse;
import vn.phsms.billing.service.InvoiceService;
import vn.phsms.shared.CurrentActor;

/** The Invoices of one Clinic, as its Customer Service Staff and Admins read them. */
@RestController
@RequestMapping("/api/v1/clinics/{id}/invoices")
class ClinicInvoiceController {

    private final InvoiceService invoices;
    private final CurrentActor currentActor;

    ClinicInvoiceController(InvoiceService invoices, CurrentActor currentActor) {
        this.invoices = invoices;
        this.currentActor = currentActor;
    }

    /**
     * The Invoices behind the Clinic's Revenue of this local date in Asia/Ho_Chi_Minh: those paid on it and those
     * refunded on it, each once, earliest paid first. The Revenue is the {@code total} of those whose {@code paidAt} is
     * on the date less the {@code total} of those whose {@code refund.refundedAt} is, both by {@code paymentMethod}.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF')")
    List<InvoiceResponse> onDate(@PathVariable UUID id, @RequestParam LocalDate date) {
        return invoices.paidOrRefundedAtClinicOn(currentActor.get(), id, date).stream()
                .map(InvoiceResponse::of)
                .toList();
    }
}
