package com.phs.billing.controller;

import com.phs.billing.dto.OwnInvoiceResponse;
import com.phs.billing.dto.PaymentLinkResponse;
import com.phs.billing.service.InvoiceService;
import com.phs.billing.service.PaymentLinkService;
import com.phs.shared.CurrentActor;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in Customer's own Invoices. */
@RestController
@RequestMapping("/api/v1/customers/me/invoices")
class OwnInvoiceController {

    private final InvoiceService invoices;
    private final PaymentLinkService paymentLinks;
    private final CurrentActor currentActor;

    OwnInvoiceController(InvoiceService invoices, PaymentLinkService paymentLinks, CurrentActor currentActor) {
        this.invoices = invoices;
        this.paymentLinks = paymentLinks;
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

    /**
     * Where the Customer transfers the whole total of an Unpaid Invoice. It is Paid once PayOS confirms the transfer,
     * shortly after it is made.
     */
    @PostMapping("/{id}/payment-links")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    PaymentLinkResponse requestPaymentLink(@PathVariable UUID id) {
        return PaymentLinkResponse.of(paymentLinks.requestOwn(currentActor.get().id(), id));
    }
}
