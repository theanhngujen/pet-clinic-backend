package vn.phsms.visits;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * What the Invoice of a completed Visit charges, at the prices the Visit recorded, each list in the order it was
 * recorded. A completed Visit takes no more of either and loses none, so it never changes.
 */
public record VisitToInvoice(
        UUID clinicId,
        UUID customerId,
        UUID petId,
        List<PerformedService> services,
        List<DispensedMedicine> medicines) {

    /**
     * A Service performed at the Visit, with the name it had then and the price the Visit charges in whole VND.
     * {@code priceOverrideReason} says why a Veterinarian charges another price than the list price; it is null unless
     * they did.
     */
    public record PerformedService(
            UUID servicePerformedId,
            String name,
            long price,
            @Nullable String priceOverrideReason) {}

    /** A prescribed Medicine, with the name and the unit price in whole VND it had then, and the units dispensed. */
    public record DispensedMedicine(UUID prescribedMedicineId, String name, int quantity, long unitPrice) {

        /** The most units of a Medicine one line may dispense. */
        public static final int MAX_QUANTITY = 10_000;
    }
}
