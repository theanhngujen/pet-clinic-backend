package com.phs.staff.dto;

import com.phs.staff.entity.StaffMember;
import java.util.UUID;

/** A Veterinarian as the front desk picks them for a Visit. */
public record VeterinarianResponse(UUID id, String username) {

    public static VeterinarianResponse of(StaffMember veterinarian) {
        return new VeterinarianResponse(veterinarian.id(), veterinarian.username());
    }
}
