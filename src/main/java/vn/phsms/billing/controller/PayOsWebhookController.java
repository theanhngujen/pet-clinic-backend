package vn.phsms.billing.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.billing.dto.PayOsWebhookRequest;
import vn.phsms.billing.payos.PayOsWebhooks;
import vn.phsms.billing.service.PaymentLinkService;

/** Where PayOS confirms bank transfers. It sends no access token: its signature shows who it is. */
@RestController
@RequestMapping("/api/v1/payos-webhooks")
class PayOsWebhookController {

    private final PayOsWebhooks webhooks;
    private final PaymentLinkService paymentLinks;

    PayOsWebhookController(PayOsWebhooks webhooks, PaymentLinkService paymentLinks) {
        this.webhooks = webhooks;
        this.paymentLinks = paymentLinks;
    }

    /**
     * Marks the Invoice Paid. A webhook with a valid signature is accepted even when it changes nothing, such as a
     * repeated one: PayOS would only send a refused one again.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void receive(@Valid @RequestBody PayOsWebhookRequest request) {
        webhooks.confirmedTransfer(request.data(), request.signature()).ifPresent(paymentLinks::recordTransfer);
    }
}
