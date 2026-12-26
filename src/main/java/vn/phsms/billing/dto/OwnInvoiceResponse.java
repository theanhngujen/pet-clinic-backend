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
 * An Invoice as its Customer sees it, with the current names of its Clinic and Pet. Amounts are whole VND:
 * {@code total} is what the Customer pays, the {@code subtotal} of the lines less the {@code discountAmount}.
 * {@code paymentMethod} and {@code paidAt} are null while it is Unpaid, and {@code refundedAt} is null until it is
 * Refunded. It never shows the reasons staff gave for a price, a Manual Discount or a Refund.
 */
public record OwnInvoiceResponse(
        UUID id,
        UUID visitId,
        UUID clinicId,
        String clinicName,
        UUID petId,
        String petName,
        InvoiceState state,
        List<OwnInvoiceLineResponse> lines,
        long subtotal,
        long discountAmount,
        long total,
        Instant issuedAt,
        @Nullable PaymentMethod paymentMethod,
        @Nullable Instant paidAt,
        @Nullable Instant refundedAt) {

    public static OwnInvoiceResponse of(NamedInvoice named) {
        var invoice = named.invoice();
        return new OwnInvoiceResponse(
                invoice.id(),
                invoice.visitId(),
                invoice.clinicId(),
                named.clinicName(),
                invoice.petId(),
                named.petName(),
                invoice.state(),
                named.lines().stream()
                        .filter(line -> line.quantity() > 0)
                        .map(OwnInvoiceLineResponse::of)
                        .toList(),
                invoice.subtotal(),
                invoice.manualDiscount().map(ManualDiscount::amount).orElse(0L),
                invoice.total(),
                invoice.issuedAt(),
                invoice.paymentMethod().orElse(null),
                invoice.paidAt().orElse(null),
                invoice.refund().map(Refund::refundedAt).orElse(null));
    }

    /** A Service performed or a Medicine dispensed at the Visit, with the name it had then. */
    public record OwnInvoiceLineResponse(
            InvoiceLine.Kind kind, String name, int quantity, long unitPrice, long amount) {

        private static OwnInvoiceLineResponse of(InvoiceLine line) {
            return new OwnInvoiceLineResponse(
                    line.kind(), line.name(), line.quantity(), line.unitPrice(), line.amount());
        }
    }
}
