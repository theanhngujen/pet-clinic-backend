package vn.phsms.customers.dto;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.customers.entity.Microchip;

/**
 * The Microchip a Pet carries. {@code implantedOn} is null when the date is not known. {@code visitId},
 * {@code clinicId} and {@code clinicName} say at which Visit of which Clinic, by its current name, it was implanted;
 * all three are null when it was implanted elsewhere.
 */
public record MicrochipResponse(
        String number,
        @Nullable LocalDate implantedOn,
        @Nullable UUID visitId,
        @Nullable UUID clinicId,
        @Nullable String clinicName) {

    /** Takes the name of the Clinic from these names by id, which hold at least its own. */
    static MicrochipResponse of(Microchip microchip, Map<UUID, String> clinicNames) {
        return new MicrochipResponse(
                microchip.number().digits(),
                microchip.implantedOn().orElse(null),
                microchip.visitId().orElse(null),
                microchip.clinicId().orElse(null),
                microchip.clinicId().map(clinicNames::get).orElse(null));
    }
}
