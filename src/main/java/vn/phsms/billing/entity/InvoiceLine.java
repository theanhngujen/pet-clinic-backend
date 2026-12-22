package vn.phsms.billing.entity;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A Service performed or a Medicine dispensed at the Visit, as its Invoice charges it, with the name it had then and
 * its price in whole VND. It has the id of the Service performed or the prescribed Medicine. A Service has the quantity
 * 1, or, as a Medicine, zero once an edit took it off the Invoice. {@code priceOverrideReason} is null unless a
 * Veterinarian overrode the price of the Service.
 */
@Embeddable
public record InvoiceLine(
        UUID id,
        @Enumerated(EnumType.STRING) Kind kind,
        String name,
        @Nullable String priceOverrideReason,
        int quantity,
        long unitPrice) {

    public static InvoiceLine ofService(UUID id, String name, long price, @Nullable String priceOverrideReason) {
        return new InvoiceLine(id, Kind.SERVICE, name, priceOverrideReason, 1, price);
    }

    public static InvoiceLine ofMedicine(UUID id, String name, int quantity, long unitPrice) {
        return new InvoiceLine(id, Kind.MEDICINE, name, null, quantity, unitPrice);
    }

    /** The same line, charged for another quantity: zero takes it off the Invoice. */
    InvoiceLine withQuantity(int newQuantity) {
        return new InvoiceLine(id, kind, name, priceOverrideReason, newQuantity, unitPrice);
    }

    /** In whole VND, what the Invoice charges for it. */
    public long amount() {
        return quantity * unitPrice;
    }

    /** What an Invoice charges for. */
    public enum Kind {
        SERVICE,
        MEDICINE
    }
}
