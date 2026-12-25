package vn.phsms.visits.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.service.ReadableAnesthesiaConsent;

/**
 * An Anesthesia Consent as staff see it: who signed and when, in local time in Asia/Ho_Chi_Minh, and which staff member
 * recorded it and when. {@code photoUrl} reads the photo of the signed paper for 15 minutes, without an access token.
 * {@code replacedAt} is when a later one took its place, and null for the one in force.
 */
public record AnesthesiaConsentResponse(
        UUID id,
        UUID visitId,
        String signerName,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime signedAt,
        URI photoUrl,
        UUID recordedBy,
        String recordedByUsername,
        Instant recordedAt,
        @Nullable Instant replacedAt) {

    public static AnesthesiaConsentResponse of(ReadableAnesthesiaConsent readable) {
        var anesthesiaConsent = readable.anesthesiaConsent();
        return new AnesthesiaConsentResponse(
                anesthesiaConsent.id(),
                anesthesiaConsent.visitId(),
                anesthesiaConsent.signerName(),
                anesthesiaConsent.signedAt(),
                readable.photoUrl(),
                anesthesiaConsent.recordedBy(),
                readable.recordedByUsername(),
                anesthesiaConsent.recordedAt(),
                anesthesiaConsent.replacedAt().orElse(null));
    }
}
