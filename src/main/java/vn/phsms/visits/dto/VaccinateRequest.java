package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A Vaccine of the catalog a Veterinarian gives to the Pet at the Visit. {@code nextDueDate} is a local date in
 * Asia/Ho_Chi_Minh after today; left out or null, it is today plus the interval of the Vaccine.
 */
public record VaccinateRequest(
        @NotNull UUID vaccineId, @Nullable LocalDate nextDueDate) {}
