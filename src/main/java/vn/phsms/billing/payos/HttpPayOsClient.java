package vn.phsms.billing.payos;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import vn.phsms.shared.DomainException;

/** Calls the PayOS API for payment requests: https://payos.vn/docs/api/. */
@Component
class HttpPayOsClient implements PayOsClient {

    private static final String LINKS = "/v2/payment-requests";
    private static final String LINK = LINKS + "/{orderCode}";
    private static final String SUCCESS = "00";

    private final RestClient payOs;
    private final PayOsSignatures signatures;
    private final String returnUrl;

    HttpPayOsClient(RestClient payOsRestClient, PayOsSignatures signatures, PayOsSettings settings) {
        this.payOs = payOsRestClient;
        this.signatures = signatures;
        this.returnUrl = settings.returnUrl().toString();
    }

    @Override
    public CreatedLink create(long orderCode, long amount) {
        // Shown on the bank statement. Banks not linked through PayOS allow nine characters, which every order code
        // fits in when written in base 36.
        var description = Long.toString(orderCode, Character.MAX_RADIX).toUpperCase(Locale.ROOT);
        var fields = Map.<String, Object>of(
                "orderCode", orderCode,
                "amount", amount,
                "description", description,
                "returnUrl", returnUrl,
                "cancelUrl", returnUrl);
        var signed = new HashMap<>(fields);
        signed.put("signature", signatures.sign(fields));
        var link = send(payOs.post()
                        .uri(LINKS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(signed))
                .successful();
        if (link.checkoutUrl() == null || link.qrCode() == null) {
            throw unavailable("PayOS created a Payment Link without a checkout page or QR code", null);
        }
        return new CreatedLink(link.checkoutUrl(), link.qrCode());
    }

    @Override
    public LinkReport reportOn(long orderCode) {
        var link = send(payOs.get().uri(LINK, orderCode)).successful();
        var amountReceived = link.amountPaid() == null ? 0 : link.amountPaid();
        return new LinkReport(statusOf(link.status(), amountReceived > 0), amountReceived);
    }

    private static LinkStatus statusOf(@Nullable String status, boolean isMoneyReceived) {
        return switch (status) {
            case "PENDING" -> LinkStatus.OPEN;
            case "PROCESSING" -> LinkStatus.TRANSFERRING;
            case "UNDERPAID", "PAID" -> isMoneyReceived ? LinkStatus.RECEIVED : LinkStatus.TRANSFERRING;
            // A part of the amount may have arrived before the link was closed.
            case "CANCELLED", "EXPIRED", "FAILED" -> isMoneyReceived ? LinkStatus.RECEIVED : LinkStatus.CLOSED;
            case null, default -> throw unavailable("PayOS reported the unknown status " + status, null);
        };
    }

    /** PayOS refuses to cancel a link that was paid or cancelled, with a code it does not document. */
    @Override
    public void cancel(long orderCode) {
        var answer = send(payOs.post()
                .uri(LINK + "/cancel", orderCode)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of()));
        if (!answer.isSuccessful() && reportOn(orderCode).status() == LinkStatus.OPEN) {
            throw refused(answer);
        }
    }

    /** PayOS answers most refusals with 200 and a code of its own, and some with a 4xx status and the same body. */
    private static Answer send(RestClient.RequestHeadersSpec<?> request) {
        try {
            var answer = request.retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (_, _) -> {})
                    .body(Answer.class);
            if (answer == null) {
                throw unavailable("PayOS answered with an empty body", null);
            }
            return answer;
        } catch (RestClientException e) {
            throw unavailable("PayOS cannot be reached right now; try again later", e);
        }
    }

    private static DomainException refused(Answer answer) {
        return unavailable("PayOS refused the request with the code " + answer.code() + ": " + answer.desc(), null);
    }

    private static DomainException unavailable(String message, @Nullable Throwable cause) {
        return new DomainException("payos-unavailable", HttpStatus.SERVICE_UNAVAILABLE, message, cause);
    }

    /** What PayOS answers to every request; {@code data} is null unless it did what was asked. */
    private record Answer(
            @Nullable String code,
            @Nullable String desc,
            @Nullable Link data) {

        boolean isSuccessful() {
            return SUCCESS.equals(code);
        }

        Link successful() {
            if (!isSuccessful() || data == null) {
                throw refused(this);
            }
            return data;
        }
    }

    /** The parts of a Payment Link we read; which of them PayOS sends depends on the request. */
    private record Link(
            @Nullable String checkoutUrl,
            @Nullable String qrCode,
            @Nullable String status,
            @Nullable Long amountPaid) {}
}
