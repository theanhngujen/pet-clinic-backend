package com.phs.billing.controller;

import com.phs.billing.dto.InvoiceResponse;
import com.phs.billing.service.InvoiceService;
import com.phs.shared.CurrentActor;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The one Invoice of a Visit, as the Customer Service Staff of its Clinic and Admins read it. */
@RestController
@RequestMapping("/api/v1/visits/{id}/invoice")
class VisitInvoiceController {

    private final InvoiceService invoices;
    private final CurrentActor currentActor;

    VisitInvoiceController(InvoiceService invoices, CurrentActor currentActor) {
        this.invoices = invoices;
        this.currentActor = currentActor;
    }

    /**
     * Issued shortly after the Visit is completed; until then it answers invoice-not-found. An unknown Visit answers
     * visit-not-found to an Admin, and invoice-not-found to staff, as a Visit of another Clinic does.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'CUSTOMER_SERVICE_STAFF')")
    InvoiceResponse get(@PathVariable UUID id) {
        return InvoiceResponse.of(invoices.ofVisit(currentActor.get(), id));
    }
}
