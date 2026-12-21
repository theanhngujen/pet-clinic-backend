package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** A Service of the catalog that was performed for the Pet at the Visit. */
public record AddServiceRequest(@NotNull UUID serviceId) {}
