package vn.phsms.support.fakes;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Collection;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpStatus;
import vn.phsms.billing.payos.CreatedLink;
import vn.phsms.billing.payos.LinkReport;
import vn.phsms.billing.payos.PayOsClient;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.ExternalCall;

/**
 * The PayOS fake: it keeps the Payment Links the application creates, and makes the signed webhooks PayOS sends about
 * transfers.
 */
public final class FakePayOs implements PayOsClient {

    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec checksumKey;
    private final Map<Long, Link> links = new ConcurrentHashMap<>();
    private final Map<Long, LinkReport> reports = new ConcurrentHashMap<>();
    private volatile Runnable whileAnswering = () -> {};
    private volatile boolean unavailable;

    public FakePayOs(String checksumKey) {
        this.checksumKey = new SecretKeySpec(checksumKey.getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    /** Every Payment Link that was created during the test, open or not. */
    public Collection<Link> created() {
        return List.copyOf(links.values());
    }

    /** The one Payment Link that was created during the test, failing the test when there is none or more. */
    public Link onlyLink() {
        var created = created();
        if (created.size() != 1) {
            throw new AssertionError("Expected one Payment Link at PayOS but there are " + created);
        }
        return created.iterator().next();
    }

    public Link linkAt(String checkoutUrl) {
        return links.values().stream()
                .filter(link -> link.checkoutUrl().equals(checkoutUrl))
                .findAny()
                .orElseThrow(() -> new AssertionError("PayOS has no checkout page " + checkoutUrl));
    }

    /** The Payment Links that can still be paid. */
    public Collection<Link> open() {
        return created().stream()
                .filter(link -> reports.get(link.orderCode()).status() == LinkStatus.OPEN)
                .toList();
    }

    /** The Customer gives up on the checkout page, which cancels the link without a webhook. */
    public void cancelOnCheckoutPage(String checkoutUrl) {
        reports.put(linkAt(checkoutUrl).orderCode(), new LinkReport(LinkStatus.CLOSED, 0));
    }

    /** The Customer transfers the amount, and the bank has not finished yet. */
    public void startTransferTo(String checkoutUrl) {
        reports.put(linkAt(checkoutUrl).orderCode(), new LinkReport(LinkStatus.TRANSFERRING, 0));
    }

    /** The full amount arrives at PayOS, which sends no webhook about it. */
    public void transferTo(String checkoutUrl) {
        transferTo(checkoutUrl, linkAt(checkoutUrl).amount());
    }

    /** This amount in whole VND arrives at PayOS, on top of what arrived before, and no webhook is sent about it. */
    public void transferTo(String checkoutUrl, long amount) {
        reports.computeIfPresent(
                linkAt(checkoutUrl).orderCode(),
                (_, before) -> new LinkReport(LinkStatus.RECEIVED, before.amountReceived() + amount));
    }

    /** Runs this while the application waits for PayOS to create a link or report its status, once. */
    public void whileAnswering(Runnable action) {
        whileAnswering = action;
    }

    /** Fails every request until {@link #recover}. */
    public void fail() {
        unavailable = true;
    }

    public void recover() {
        unavailable = false;
    }

    /** The webhook PayOS sends once the full amount was transferred for the link with this checkout page. */
    public Map<String, Object> confirmationOf(String checkoutUrl) {
        var link = linkAt(checkoutUrl);
        return signedWebhook(transfer(link.orderCode(), link.amount()));
    }

    /** What PayOS reports of a transfer of this amount in whole VND for the link with this order code. */
    public static Map<String, Object> transfer(long orderCode, long amount) {
        var transfer = new HashMap<String, Object>(Map.of(
                "orderCode", orderCode,
                "amount", amount,
                "description", "Chuyển khoản",
                "accountNumber", "12345678",
                "reference", "TF260601090500",
                "transactionDateTime", "2026-06-01 09:05:00",
                "currency", "VND",
                "paymentLinkId", "124c33293c43417ab7879e14c8d9eb18",
                "code", "00",
                "desc", "Thành công"));
        transfer.put("counterAccountName", null);
        return transfer;
    }

    /** A webhook about this transfer, signed by PayOS. */
    public Map<String, Object> signedWebhook(Map<String, Object> transfer) {
        return webhook(transfer, sign(transfer));
    }

    /** A webhook about this transfer with whatever signature. */
    public static Map<String, Object> webhook(Map<String, Object> transfer, String signature) {
        return Map.of("code", "00", "desc", "success", "success", true, "data", transfer, "signature", signature);
    }

    private String sign(Map<String, Object> transfer) {
        var signed = new TreeMap<>(transfer)
                .entrySet().stream()
                        .map(field -> field.getKey() + "=" + (field.getValue() == null ? "" : field.getValue()))
                        .collect(Collectors.joining("&"));
        try {
            var mac = Mac.getInstance(ALGORITHM);
            mac.init(checksumKey);
            return HexFormat.of().formatHex(mac.doFinal(signed.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot sign the webhook", e);
        }
    }

    @Override
    public CreatedLink create(long orderCode, long amount) {
        ExternalCall.refuseInsideTransaction();
        requireAvailable();
        var link = new Link(orderCode, amount);
        links.put(orderCode, link);
        reports.put(orderCode, new LinkReport(LinkStatus.OPEN, 0));
        runWhileAnswering();
        return new CreatedLink(link.checkoutUrl(), link.qrCode());
    }

    @Override
    public LinkReport reportOn(long orderCode) {
        ExternalCall.refuseInsideTransaction();
        requireAvailable();
        var report = reports.getOrDefault(orderCode, new LinkReport(LinkStatus.CLOSED, 0));
        runWhileAnswering();
        return report;
    }

    @Override
    public void cancel(long orderCode) {
        ExternalCall.refuseInsideTransaction();
        requireAvailable();
        reports.replace(orderCode, new LinkReport(LinkStatus.OPEN, 0), new LinkReport(LinkStatus.CLOSED, 0));
    }

    private void runWhileAnswering() {
        var action = whileAnswering;
        whileAnswering = () -> {};
        action.run();
    }

    private void requireAvailable() {
        if (unavailable) {
            throw new DomainException("payos-unavailable", HttpStatus.SERVICE_UNAVAILABLE, "Set by the test");
        }
    }

    public void reset() {
        links.clear();
        reports.clear();
        whileAnswering = () -> {};
        unavailable = false;
    }

    /** A Payment Link at PayOS, for a transfer of this amount in whole VND. */
    public record Link(long orderCode, long amount) {

        public String checkoutUrl() {
            return "https://pay.payos.example/web/" + orderCode;
        }

        /** The text the QR code holds. */
        public String qrCode() {
            return "qr-of-" + orderCode;
        }
    }
}
