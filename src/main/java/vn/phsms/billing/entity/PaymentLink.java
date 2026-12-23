package vn.phsms.billing.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A request at PayOS to transfer the full amount of one Invoice, by its QR code or on its checkout page. */
@Entity
@Table(schema = "billing", name = "payment_link")
public class PaymentLink {

    /** Nine characters in base 36, and well within the whole numbers JSON holds exactly. */
    private static final long ORDER_CODE_LIMIT = 101_559_956_668_416L;

    private static final SecureRandom RANDOM = new SecureRandom();

    @Id
    private Long orderCode;

    @Version
    private @Nullable Long version;

    private UUID invoiceId;

    private long amount;

    @Enumerated(EnumType.STRING)
    private PaymentLinkState state;

    private String checkoutUrl;

    private String qrCode;

    private Instant createdAt;

    protected PaymentLink() {
        // For JPA.
    }

    /** A link PayOS just created under this order code. */
    public static PaymentLink open(
            long orderCode, UUID invoiceId, long amount, String checkoutUrl, String qrCode, Instant now) {
        var link = new PaymentLink();
        link.orderCode = orderCode;
        link.invoiceId = invoiceId;
        link.amount = amount;
        link.state = PaymentLinkState.OPEN;
        link.checkoutUrl = checkoutUrl;
        link.qrCode = qrCode;
        link.createdAt = now;
        return link;
    }

    /** A new order code. It is random, so installations that share a payment channel do not use the same ones. */
    public static long newOrderCode() {
        return RANDOM.nextLong(1, ORDER_CODE_LIMIT);
    }

    /** The Customer should not pay it any more. Only an open link is cancelled. */
    public void cancel() {
        if (state != PaymentLinkState.OPEN) {
            throw new IllegalStateException("Payment Link " + orderCode + " is not open");
        }
        state = PaymentLinkState.CANCELLED;
    }

    /** Its transfer paid the Invoice, even when the link was cancelled before the transfer arrived. */
    public void markPaid() {
        if (isPaid()) {
            throw new IllegalStateException("Payment Link " + orderCode + " was already paid");
        }
        state = PaymentLinkState.PAID;
    }

    public boolean isPaid() {
        return state == PaymentLinkState.PAID;
    }

    public long orderCode() {
        return orderCode;
    }

    /** In whole VND, the total of the Invoice when the link was created. */
    public long amount() {
        return amount;
    }

    public String checkoutUrl() {
        return checkoutUrl;
    }

    /** The text the QR code holds. */
    public String qrCode() {
        return qrCode;
    }
}
