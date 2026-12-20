package vn.phsms.staff.dto;

import java.util.UUID;
import vn.phsms.staff.entity.StaffMember;

/** A Veterinarian as the front desk picks them for a Visit. */
public record VeterinarianResponse(UUID id, String username) {

    public static VeterinarianResponse of(StaffMember veterinarian) {
        return new VeterinarianResponse(veterinarian.id(), veterinarian.username());
    }
}
