package vn.phsms.visits.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import vn.phsms.visits.VisitToInvoice.DispensedMedicine;

/**
 * A Medicine of the catalog a Veterinarian prescribes, how the Customer gives it to the Pet, and how many units the
 * Clinic dispenses.
 */
public record PrescribeRequest(
        @NotNull UUID medicineId,
        @NotBlank @Size(max = 500) String dosage,

        @NotNull @Positive @Max(DispensedMedicine.MAX_QUANTITY)
        Integer quantity) {}
