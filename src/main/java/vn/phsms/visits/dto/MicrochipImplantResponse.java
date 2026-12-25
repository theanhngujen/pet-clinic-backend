package vn.phsms.visits.dto;

import java.time.LocalDate;
import java.util.UUID;
import vn.phsms.customers.ImplantedMicrochip;

/** A Microchip implanted at a Visit, on this local date in Asia/Ho_Chi_Minh. The Pet shows it from then on. */
public record MicrochipImplantResponse(UUID visitId, UUID petId, String number, LocalDate implantedOn) {

    public static MicrochipImplantResponse of(ImplantedMicrochip implanted) {
        return new MicrochipImplantResponse(
                implanted.visitId(), implanted.petId(), implanted.number(), implanted.implantedOn());
    }
}
