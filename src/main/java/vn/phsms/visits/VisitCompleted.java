package vn.phsms.visits;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** A Visit was completed. {@code appointmentId} is null for a walk-in and an Emergency Visit. */
public record VisitCompleted(UUID visitId, @Nullable UUID appointmentId) {}
