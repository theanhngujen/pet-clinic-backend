package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * The Anesthesia Consent a Customer signed on paper: the name of who signed, the local date and time in
 * Asia/Ho_Chi_Minh they signed at, not in the future, and the photo of the paper uploaded for the Visit.
 */
public record RecordAnesthesiaConsentRequest(
        @NotBlank @Size(max = 200) String signerName,
        @NotNull LocalDateTime signedAt,
        @NotNull UUID photoId) {}
