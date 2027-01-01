package com.phs.catalog.dto;

import com.phs.catalog.entity.Vaccine;
import com.phs.shared.Species;
import java.util.UUID;

/**
 * A Vaccine as the API shows it; each of its Vaccinations is billed as the Service {@code serviceId}. {@code active} is
 * false once it is deactivated. An edit sends back the {@code version} it is based on.
 */
public record VaccineResponse(
        UUID id, String name, Species species, int nextDoseIntervalDays, UUID serviceId, boolean active, long version) {

    public static VaccineResponse of(Vaccine vaccine) {
        return new VaccineResponse(
                vaccine.id(),
                vaccine.name(),
                vaccine.species(),
                vaccine.nextDoseIntervalDays(),
                vaccine.serviceId(),
                vaccine.active(),
                vaccine.savedVersion());
    }
}
