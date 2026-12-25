package vn.phsms.visits.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.service.NamedHealthCertificate;

/**
 * A Health Certificate as staff and Admins see it: the fields of {@link HealthCertificateResponse}, and beside them why
 * it was revoked and which Veterinarian did, with their current username. These are null unless it was revoked, and the
 * Customer never sees them.
 */
public record StaffHealthCertificateResponse(
        @JsonUnwrapped HealthCertificateResponse healthCertificate,
        @Nullable String revocationReason,
        @Nullable UUID revokedBy,
        @Nullable String revokedByUsername) {

    public static StaffHealthCertificateResponse of(NamedHealthCertificate named) {
        var healthCertificate = named.healthCertificate();
        return new StaffHealthCertificateResponse(
                HealthCertificateResponse.of(healthCertificate),
                healthCertificate.revocationReason().orElse(null),
                healthCertificate.revokedBy().orElse(null),
                named.revokedByUsername());
    }
}
