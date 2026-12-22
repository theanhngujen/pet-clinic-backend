package vn.phsms.billing.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.billing.entity.LineQuantity;
import vn.phsms.billing.entity.ManualDiscount;
import vn.phsms.shared.PriceLimit;

/**
 * What an Unpaid Invoice charges from now on: its lines, its Manual Discount, or none when that is left out, and the
 * {@code version} the client last read. A line that is left out is charged nothing, until an edit brings it back.
 */
public record EditInvoiceRequest(
        @NotNull List<@Valid @NotNull Line> lines,
        @Valid @Nullable Discount manualDiscount,
        @NotNull Long version) {

    public List<LineQuantity> toLineQuantities() {
        return lines.stream()
                .map(line -> new LineQuantity(line.id, line.quantity))
                .toList();
    }

    public Optional<ManualDiscount> toManualDiscount() {
        return Optional.ofNullable(manualDiscount)
                .map(discount -> new ManualDiscount(discount.amount, discount.reason));
    }

    /** A line of the Invoice to charge, and its quantity, which is 1 for a Service. */
    public record Line(
            @NotNull UUID id,
            @NotNull @Positive @Max(10_000) Integer quantity) {}

    /** The amount to take off in whole VND, at most what the lines add up to, and why. */
    public record Discount(
            @NotNull @Positive @Max(PriceLimit.MAX_VND) Long amount,
            @NotBlank @Size(max = 500) String reason) {}
}
