package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** A Visit without an Appointment: an Emergency Visit when {@code emergency} is true, otherwise a walk-in. */
public record StartVisitRequest(
        @NotNull UUID petId,
        @NotNull UUID veterinarianId,
        @NotNull Boolean emergency) {}
