package vn.phsms.billing.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.billing.entity.InvoiceLine;
import vn.phsms.billing.entity.InvoiceState;
import vn.phsms.billing.entity.ManualDiscount;
import vn.phsms.billing.entity.PaymentMethod;
import vn.phsms.billing.entity.Refund;
import vn.phsms.billing.service.NamedInvoice;

/**
 * An Invoice as Customer Service Staff see it, with the current names of its Clinic, Customer and Pet. Amounts are
 * whole VND: {@code total} is what the Customer pays, the {@code subtotal} of the lines less the Manual Discount, which
 * is null unless one was given. {@code customerName} is null for a Customer who signed up in the app and has not given
 * it yet. {@code paymentMethod} and {@code paidAt} are null while it is Unpaid, and {@code refund} is null until it is
 * Refunded. An edit sends back the {@code version} it is based on.
 */
public record InvoiceResponse(
        UUID id,
        UUID visitId,
        UUID clinicId,
        String clinicName,
        UUID customerId,
        @Nullable String customerName,
        UUID petId,
        String petName,
        InvoiceState state,
        List<InvoiceLineResponse> lines,
        long subtotal,
        @Nullable ManualDiscountResponse manualDiscount,
        long total,
        Instant issuedAt,
        @Nullable PaymentMethod paymentMethod,
        @Nullable Instant paidAt,
        @Nullable RefundResponse refund,
        long version) {

    public static InvoiceResponse of(NamedInvoice named) {
        var invoice = named.invoice();
        return new InvoiceResponse(
                invoice.id(),
                invoice.visitId(),
                invoice.clinicId(),
                named.clinicName(),
                invoice.customerId(),
                named.customerName(),
                invoice.petId(),
                named.petName(),
                invoice.state(),
                named.lines().stream().map(InvoiceLineResponse::of).toList(),
                invoice.subtotal(),
                invoice.manualDiscount().map(ManualDiscountResponse::of).orElse(null),
                invoice.total(),
                invoice.issuedAt(),
                invoice.paymentMethod().orElse(null),
                invoice.paidAt().orElse(null),
                invoice.refund().map(RefundResponse::of).orElse(null),
                invoice.savedVersion());
    }

    /**
     * A Service performed or a Medicine dispensed at the Visit, with the name it had then. {@code priceOverrideReason}
     * says why a Veterinarian charges another price than the list price; it is null unless they did. A line that an
     * edit took off the Invoice stays here with the quantity zero.
     */
    public record InvoiceLineResponse(
            UUID id,
            InvoiceLine.Kind kind,
            String name,
            @Nullable String priceOverrideReason,
            int quantity,
            long unitPrice,
            long amount) {

        private static InvoiceLineResponse of(InvoiceLine line) {
            return new InvoiceLineResponse(
                    line.id(),
                    line.kind(),
                    line.name(),
                    line.priceOverrideReason(),
                    line.quantity(),
                    line.unitPrice(),
                    line.amount());
        }
    }

    /** What Customer Service Staff took off the Invoice, in whole VND, and why. */
    public record ManualDiscountResponse(long amount, String reason) {

        private static ManualDiscountResponse of(ManualDiscount discount) {
            return new ManualDiscountResponse(discount.amount(), discount.reason());
        }
    }

    /** Why and how the whole total was returned to the Customer. */
    public record RefundResponse(String reason, PaymentMethod method, Instant refundedAt) {

        private static RefundResponse of(Refund refund) {
            return new RefundResponse(refund.reason(), refund.method(), refund.refundedAt());
        }
    }
}
