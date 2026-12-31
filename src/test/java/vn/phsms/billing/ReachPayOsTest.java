package vn.phsms.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static vn.phsms.billing.BillingApi.payInCash;
import static vn.phsms.billing.BillingApi.requestInvoiceOfVisit;
import static vn.phsms.billing.BillingApi.requestPaymentLink;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.phsms.support.AnotherInstance;

/** Runs the application against a PayOS that answers over HTTP with the examples of https://payos.vn/docs/api/. */
class ReachPayOsTest extends WithUnpaidInvoice {

    private static final String CREATED = """
            {"code": "00", "desc": "success", "data": {"bin": "970422", "accountNumber": "113366668888",
             "accountName": "PHSMS", "amount": 270000, "description": "ABC", "orderCode": 123, "currency": "VND",
             "paymentLinkId": "124c33293c934a85be5b7f8761a27a07", "status": "PENDING",
             "checkoutUrl": "https://pay.payos.vn/web/124c33293c934a85be5b7f8761a27a07",
             "qrCode": "00020101021238570010A000000727"}, "signature": "aec38349"}
            """;

    private static final String REFUSED = """
            {"code": "20", "desc": "Thông tin truyền lên không đúng"}
            """;

    private final Map<String, String> answers = new ConcurrentHashMap<>();
    private final List<Request> requests = new CopyOnWriteArrayList<>();
    private HttpServer server;

    @BeforeEach
    void startPayOs() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            var path = exchange.getRequestURI().getPath();
            requests.add(new Request(
                    exchange.getRequestMethod(),
                    path,
                    exchange.getRequestHeaders().getFirst("x-client-id"),
                    exchange.getRequestHeaders().getFirst("x-api-key"),
                    body));
            var kind = path.endsWith("/cancel") ? "cancel" : exchange.getRequestMethod();
            var answer = answers.getOrDefault(kind, REFUSED).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, answer.length);
            exchange.getResponseBody().write(answer);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopPayOs() {
        server.stop(0);
    }

    @Test
    void payment_link_is_created_with_a_signed_request_and_reused_while_payos_keeps_it_open() {
        // given
        answers.put("POST", CREATED);
        answers.put("GET", status("PENDING"));

        try (var instance = startInstance()) {
            var staff = signedInTo(instance, customerServiceStaffMember);

            // when
            var created = requestPaymentLink(staff, invoice.id());
            var reused = requestPaymentLink(staff, invoice.id());

            // then
            created.expectStatus().isCreated().expectBody().json("""
                    {"amount": 270000, "qrCode": "00020101021238570010A000000727",
                     "checkoutUrl": "https://pay.payos.vn/web/124c33293c934a85be5b7f8761a27a07"}
                    """);
            reused.expectStatus().isCreated();
        }
        assertThat(requests).hasSize(2);
        var creation = requests.getFirst();
        Map<String, Object> sent = JsonPath.read(creation.body(), "$");
        var signature = sent.remove("signature");
        assertThat(creation.method()).isEqualTo("POST");
        assertThat(creation.path()).isEqualTo("/v2/payment-requests");
        assertThat(creation.clientId()).isEqualTo("phsms-test");
        assertThat(creation.apiKey()).isEqualTo("test");
        assertThat(sent)
                .containsOnlyKeys("orderCode", "amount", "description", "returnUrl", "cancelUrl")
                .containsEntry("amount", 270_000)
                .containsEntry("returnUrl", "https://app.example.com/payments");
        assertThat(sent.get("description").toString()).matches("[0-9A-Z]{1,9}");
        assertThat(signature).isEqualTo(payOs.signedWebhook(sent).get("signature"));
        assertThat(requests.getLast().method()).isEqualTo("GET");
        assertThat(requests.getLast().path()).isEqualTo("/v2/payment-requests/" + sent.get("orderCode"));
    }

    @Test
    void link_is_replaced_once_payos_closed_it_but_not_once_money_arrived_or_is_on_its_way() {
        // given
        answers.put("POST", CREATED);

        try (var instance = startInstance()) {
            var staff = signedInTo(instance, customerServiceStaffMember);
            requestPaymentLink(staff, invoice.id()).expectStatus().isCreated();

            // when
            answers.put("GET", status("PROCESSING"));
            var whileProcessing = requestPaymentLink(staff, invoice.id());
            answers.put("GET", status("UNDERPAID", 100_000));
            var whenUnderpaid = requestPaymentLink(staff, invoice.id());
            answers.put("GET", status("EXPIRED", 100_000));
            var whenExpiredAfterAPart = requestPaymentLink(staff, invoice.id());
            answers.put("GET", status("CANCELLED"));
            var whenCancelled = requestPaymentLink(staff, invoice.id());

            // then
            expectRefused(whileProcessing, 409, "bank-transfer-in-progress");
            expectRefused(whenUnderpaid, 409, "bank-transfer-amount-differs");
            expectRefused(whenExpiredAfterAPart, 409, "bank-transfer-amount-differs");
            whenCancelled.expectStatus().isCreated();
        }
        assertThat(requests).extracting(Request::method).containsExactly("POST", "GET", "GET", "GET", "GET", "POST");
    }

    @Test
    void invoice_is_paid_once_payos_reports_that_the_total_arrived() {
        // given
        answers.put("POST", CREATED);
        answers.put("GET", status("PAID", 270_000));

        try (var instance = startInstance()) {
            var staff = signedInTo(instance, customerServiceStaffMember);
            requestPaymentLink(staff, invoice.id()).expectStatus().isCreated();

            // when
            var response = requestPaymentLink(staff, invoice.id());

            // then
            expectRefused(response, 409, "invoice-already-paid");
            requestInvoiceOfVisit(staff, visitId).expectBody().json("""
                    {"state": "PAID", "paymentMethod": "BANK_TRANSFER", "total": 270000}
                    """);
        }
    }

    @Test
    void cash_payment_cancels_the_link_at_payos_which_may_have_closed_it_already() {
        // given
        answers.put("POST", CREATED);
        answers.put("cancel", REFUSED);
        answers.put("GET", status("EXPIRED"));

        try (var instance = startInstance()) {
            var staff = signedInTo(instance, customerServiceStaffMember);
            requestPaymentLink(staff, invoice.id()).expectStatus().isCreated();

            // when
            payInCash(staff, invoice.id(), 270_000);

            // then
            await().untilAsserted(() -> assertThat(requests).hasSize(3));
        }
        Number orderCode = JsonPath.read(requests.getFirst().body(), "$.orderCode");
        assertThat(requests.get(1).path()).isEqualTo("/v2/payment-requests/" + orderCode + "/cancel");
        assertThat(requests.get(2).path()).isEqualTo("/v2/payment-requests/" + orderCode);
    }

    @Test
    void refusal_of_payos_is_answered_with_payos_unavailable() {
        // given
        answers.put("POST", REFUSED);

        try (var instance = startInstance()) {
            // when
            var response = requestPaymentLink(signedInTo(instance, customerServiceStaffMember), invoice.id());

            // then
            expectRefused(response, 503, "payos-unavailable");
        }
    }

    @Test
    void payment_link_is_refused_with_payos_unavailable_while_payos_does_not_answer() {
        // given
        server.stop(0);

        try (var instance = startInstance()) {
            // when
            var response = requestPaymentLink(signedInTo(instance, customerServiceStaffMember), invoice.id());

            // then
            expectRefused(response, 503, "payos-unavailable");
        }
    }

    private AnotherInstance startInstance() {
        return startAnotherInstance(Map.of(
                "PHSMS_PAYOS_BASE_URL",
                "http://localhost:" + server.getAddress().getPort()));
    }

    private static String status(String status) {
        return status(status, 0);
    }

    private static String status(String status, long amountPaid) {
        return """
                {"code": "00", "desc": "success", "data": {"id": "124c33293c934a85be5b7f8761a27a07", "orderCode": 123,
                 "amount": 270000, "amountPaid": %d, "amountRemaining": %d, "status": "%s",
                 "createdAt": "2024-01-15T10:30:00.000Z", "transactions": []}, "signature": "bec38349"}
                """.formatted(amountPaid, 270_000 - amountPaid, status);
    }

    /** What the application asked PayOS. */
    private record Request(String method, String path, String clientId, String apiKey, String body) {}
}
