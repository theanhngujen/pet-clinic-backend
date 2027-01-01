package com.phs.clinics.dto;

import com.phs.clinics.entity.Clinic;
import java.util.UUID;

/**
 * A Clinic as the API shows it; {@code active} is false once the Clinic is deactivated. An edit sends back the
 * {@code version} it is based on.
 */
public record ClinicResponse(UUID id, String name, String address, String phone, boolean active, long version) {

    public static ClinicResponse of(Clinic clinic) {
        return new ClinicResponse(
                clinic.id(), clinic.name(), clinic.address(), clinic.phone(), clinic.active(), clinic.savedVersion());
    }
}
