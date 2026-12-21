package vn.phsms.catalog.dto;

import java.util.UUID;
import vn.phsms.catalog.entity.Vaccine;
import vn.phsms.shared.Species;

/**
 * A Vaccine as the API shows it; {@code active} is false once it is deactivated. An edit sends back the
 * {@code version} it is based on.
 */
public record VaccineResponse(
        UUID id, String name, Species species, int nextDoseIntervalDays, boolean active, long version) {

    public static VaccineResponse of(Vaccine vaccine) {
        return new VaccineResponse(
                vaccine.id(),
                vaccine.name(),
                vaccine.species(),
                vaccine.nextDoseIntervalDays(),
                vaccine.active(),
                vaccine.savedVersion());
    }
}
