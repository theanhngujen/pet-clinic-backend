package vn.phsms.visits.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

/** What the Pet weighs at this Visit, to 10 grams, and the {@code version} of the Visit the client last read. */
public record RecordWeightRequest(
        @NotNull @Positive @Digits(integer = 3, fraction = 2)
        BigDecimal weightKg,

        @NotNull Long version) {}
