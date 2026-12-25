package vn.phsms.visits.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.shared.Sex;
import vn.phsms.shared.Species;
import vn.phsms.visits.entity.CertifiedVaccination;
import vn.phsms.visits.entity.HealthCertificate;

/**
 * A Health Certificate with everything the web app prints on it, as it was on the date of issue: later changes of the
 * Pet, its Customer, its Vaccinations or the Clinic do not show here. {@code microchipNumber} is null when the Pet had
 * no Microchip on record. {@code breed}, {@code sex}, {@code dateOfBirth} and {@code customerAddress} are null when
 * they were not on record, and {@code destinationCountry} when none was entered. {@code vaccinations} are those of
 * every Clinic, latest first. {@code issuedOn}, {@code expiryDate} and the dates of the Vaccinations are local dates in
 * Asia/Ho_Chi_Minh. {@code servicePerformedId} is the Service performed that the Visit charges for it, unless it was
 * revoked while the Visit was open. {@code revokedOn}, also a local date there, is null unless it was revoked: from
 * then on it no longer holds. The Customer sees nothing more about that; staff read
 * {@link StaffHealthCertificateResponse}.
 */
public record HealthCertificateResponse(
        UUID id,
        String number,
        UUID visitId,
        UUID servicePerformedId,
        UUID petId,
        String petName,
        Species species,
        @Nullable String breed,
        @Nullable Sex sex,
        @Nullable LocalDate dateOfBirth,
        @Nullable String microchipNumber,
        BigDecimal weightKg,
        String customerName,
        String customerPhoneNumber,
        @Nullable String customerAddress,
        List<CertifiedVaccinationResponse> vaccinations,
        String findings,
        @Nullable String destinationCountry,
        LocalDate issuedOn,
        LocalDate expiryDate,
        UUID veterinarianId,
        String veterinarianUsername,
        UUID clinicId,
        String clinicName,
        String clinicAddress,
        String clinicPhone,
        @Nullable LocalDate revokedOn) {

    public static HealthCertificateResponse of(HealthCertificate issued) {
        return new HealthCertificateResponse(
                issued.id(),
                issued.number(),
                issued.visitId(),
                issued.servicePerformedId(),
                issued.petId(),
                issued.petName(),
                issued.species(),
                issued.breed().orElse(null),
                issued.sex().orElse(null),
                issued.dateOfBirth().orElse(null),
                issued.microchipNumber().orElse(null),
                issued.weightKg(),
                issued.customerName(),
                issued.customerPhoneNumber(),
                issued.customerAddress().orElse(null),
                issued.vaccinations().stream()
                        .map(CertifiedVaccinationResponse::of)
                        .toList(),
                issued.findings(),
                issued.destinationCountry().orElse(null),
                issued.issuedOn(),
                issued.expiryDate(),
                issued.issuedBy(),
                issued.veterinarianUsername(),
                issued.clinicId(),
                issued.clinicName(),
                issued.clinicAddress(),
                issued.clinicPhone(),
                issued.revokedOn().orElse(null));
    }

    /** The Vaccine by the name it had then, when it was given, and when the next dose is due. */
    public record CertifiedVaccinationResponse(String vaccineName, LocalDate vaccinatedOn, LocalDate nextDueDate) {

        private static CertifiedVaccinationResponse of(CertifiedVaccination vaccination) {
            return new CertifiedVaccinationResponse(
                    vaccination.vaccineName(), vaccination.vaccinatedOn(), vaccination.nextDueDate());
        }
    }
}
