package vn.phsms.customers.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/** The Microchip a Pet already carries: the number the scanner shows, and the date it was implanted if known. */
public record RecordMicrochipRequest(
        @NotNull String number, @Nullable LocalDate implantedOn) {}
