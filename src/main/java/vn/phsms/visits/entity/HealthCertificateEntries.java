package vn.phsms.visits.entity;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import vn.phsms.shared.OptionalText;

/**
 * What a Veterinarian enters on a Health Certificate: the findings, never logged, the destination country, null when it
 * is left out or blank, and the expiry date, a local date in Asia/Ho_Chi_Minh.
 */
public record HealthCertificateEntries(
        String findings, @Nullable String destinationCountry, LocalDate expiryDate) {

    public HealthCertificateEntries {
        findings = findings.strip();
        destinationCountry = OptionalText.strippedOrNull(destinationCountry);
    }
}
