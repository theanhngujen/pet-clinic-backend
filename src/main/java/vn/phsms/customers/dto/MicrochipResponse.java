package vn.phsms.customers.dto;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import vn.phsms.customers.entity.Microchip;

/** The Microchip a Pet carries. {@code implantedOn} is null when the date is not known. */
public record MicrochipResponse(String number, @Nullable LocalDate implantedOn) {

    static MicrochipResponse of(Microchip microchip) {
        return new MicrochipResponse(
                microchip.number().digits(), microchip.implantedOn().orElse(null));
    }
}
