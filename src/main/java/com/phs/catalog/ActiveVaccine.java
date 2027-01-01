package com.phs.catalog;

import com.phs.shared.Species;
import java.util.UUID;

/**
 * A Vaccine of the catalog that can be given now to a Pet of this species, with its current name, the days from a
 * Vaccination to the Next Due Date it suggests, and the Service each Vaccination is billed as.
 */
public record ActiveVaccine(UUID vaccineId, String name, Species species, int nextDoseIntervalDays, UUID serviceId) {}
