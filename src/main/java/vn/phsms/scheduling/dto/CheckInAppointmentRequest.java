package vn.phsms.scheduling.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** The Veterinarian of the Clinic who is assigned to the Visit that the check-in starts. */
public record CheckInAppointmentRequest(@NotNull UUID veterinarianId) {}
