package vn.phsms.catalog;

import java.util.UUID;
import vn.phsms.shared.Species;

/**
 * A Vaccine of the catalog that can be given now to a Pet of this species, with its current name, the days from a
 * Vaccination to the Next Due Date it suggests, and the Service each Vaccination is billed as.
 */
public record ActiveVaccine(UUID vaccineId, String name, Species species, int nextDoseIntervalDays, UUID serviceId) {}
