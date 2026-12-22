package vn.phsms.billing.controller;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.billing.dto.OwnInvoiceResponse;
import vn.phsms.billing.service.InvoiceService;
import vn.phsms.shared.CurrentActor;

/** The signed-in Customer's own Invoices. */
@RestController
@RequestMapping("/api/v1/customers/me/invoices")
class OwnInvoiceController {

    private final InvoiceService invoices;
    private final CurrentActor currentActor;

    OwnInvoiceController(InvoiceService invoices, CurrentActor currentActor) {
        this.invoices = invoices;
        this.currentActor = currentActor;
    }

    /** The Invoices of the Customer's Pets at every Clinic, latest first, whether paid or not. */
    @GetMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    List<OwnInvoiceResponse> list() {
        return invoices.own(currentActor.get().id()).stream()
                .map(OwnInvoiceResponse::of)
                .toList();
    }
}
