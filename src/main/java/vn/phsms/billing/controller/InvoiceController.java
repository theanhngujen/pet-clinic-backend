package vn.phsms.billing.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.billing.dto.EditInvoiceRequest;
import vn.phsms.billing.dto.InvoiceResponse;
import vn.phsms.billing.dto.PayInCashRequest;
import vn.phsms.billing.dto.PaymentLinkResponse;
import vn.phsms.billing.dto.RefundRequest;
import vn.phsms.billing.service.InvoiceService;
import vn.phsms.billing.service.PaymentLinkService;
import vn.phsms.shared.CurrentActor;

/** One Invoice, as the Customer Service Staff of its Clinic settle it. */
@RestController
@RequestMapping("/api/v1/invoices/{id}")
class InvoiceController {

    private final InvoiceService invoices;
    private final PaymentLinkService paymentLinks;
    private final CurrentActor currentActor;

    InvoiceController(InvoiceService invoices, PaymentLinkService paymentLinks, CurrentActor currentActor) {
        this.invoices = invoices;
        this.paymentLinks = paymentLinks;
        this.currentActor = currentActor;
    }

    /** Allowed while the Invoice is Unpaid. Prices stay as they are: a Manual Discount lowers what is paid. */
    @PutMapping
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    InvoiceResponse edit(@PathVariable UUID id, @Valid @RequestBody EditInvoiceRequest request) {
        return InvoiceResponse.of(invoices.edit(
                currentActor.get(), id, request.toLineQuantities(), request.toManualDiscount(), request.version()));
    }

    /** Always refused: every completed Visit keeps its one Invoice, and a paid one never changes. */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    void delete(@PathVariable UUID id) {
        invoices.refuseDeletion(currentActor.get(), id);
    }

    /** Settles the Invoice at once with its whole total; from then on it never changes, except for a Refund. */
    @PostMapping("/cash-payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    InvoiceResponse payInCash(@PathVariable UUID id, @Valid @RequestBody PayInCashRequest request) {
        return InvoiceResponse.of(invoices.payInCash(currentActor.get(), id, request.amount()));
    }

    /**
     * Where the Customer transfers the whole total at the front desk. The Invoice is Paid once PayOS confirms the
     * transfer, shortly after it is made.
     */
    @PostMapping("/payment-links")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    PaymentLinkResponse requestPaymentLink(@PathVariable UUID id) {
        return PaymentLinkResponse.of(paymentLinks.request(currentActor.get(), id));
    }

    /** Records that the whole total was returned; the money itself moves outside the system. */
    @PostMapping("/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER_SERVICE_STAFF')")
    InvoiceResponse refund(@PathVariable UUID id, @Valid @RequestBody RefundRequest request) {
        return InvoiceResponse.of(invoices.refund(currentActor.get(), id, request.reason(), request.method()));
    }
}
