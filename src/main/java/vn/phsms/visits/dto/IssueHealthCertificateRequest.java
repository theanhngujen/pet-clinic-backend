package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.entity.HealthCertificateEntries;

/**
 * What a Veterinarian enters on a Health Certificate: the findings, the country the Pet travels to, which may be left
 * out or blank, and the expiry date, a local date in Asia/Ho_Chi_Minh after today. There is no default for the expiry
 * date, because it depends on the destination. Everything else on it is copied from the records of the Pet.
 */
public record IssueHealthCertificateRequest(
        @NotBlank @Size(max = 4000) String findings,
        @Size(max = 100) @Nullable String destinationCountry,
        @NotNull LocalDate expiryDate) {

    public HealthCertificateEntries entries() {
        return new HealthCertificateEntries(findings, destinationCountry, expiryDate);
    }
}
