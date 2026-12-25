package vn.phsms.visits.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.entity.VisitState;
import vn.phsms.visits.service.NamedVisit;

/**
 * A Visit as staff see it, with its Medical Record, its Surgeries, in the order they were started, and the current
 * names of its Clinic, Customer, Pet and Veterinarian. {@code appointmentId} is null for a walk-in and an Emergency
 * Visit. {@code customerName} is null for a Customer who signed up in the app and has not given it yet.
 * {@code weightKg} is null until it is recorded; recording it sends back the {@code version} it is based on, as writing
 * the Medical Record does. {@code withoutAnesthesiaConsent} is null unless a Veterinarian decided that the Visit goes
 * on without an Anesthesia Consent; it stays when one is recorded afterwards.
 */
public record VisitResponse(
        UUID id,
        VisitState state,
        boolean emergency,
        @Nullable UUID appointmentId,
        UUID clinicId,
        String clinicName,
        UUID customerId,
        @Nullable String customerName,
        UUID petId,
        String petName,
        UUID veterinarianId,
        String veterinarianUsername,
        @Nullable BigDecimal weightKg,
        Instant startedAt,
        @Nullable Instant completedAt,
        MedicalRecordResponse medicalRecord,
        List<SurgeryResponse> surgeries,
        @Nullable WithoutAnesthesiaConsentResponse withoutAnesthesiaConsent,
        long version) {

    /** Which Veterinarian decided it, with their current username, when and why. */
    public record WithoutAnesthesiaConsentResponse(
            UUID decidedBy, String decidedByUsername, Instant decidedAt, String reason) {}

    public static VisitResponse of(NamedVisit named) {
        var visit = named.visit();
        return new VisitResponse(
                visit.id(),
                visit.state(),
                visit.emergency(),
                visit.appointmentId().orElse(null),
                visit.clinicId(),
                named.clinicName(),
                visit.customerId(),
                named.customerName(),
                visit.petId(),
                named.petName(),
                visit.veterinarianId(),
                named.veterinarianUsername(),
                visit.weightKg().orElse(null),
                visit.startedAt(),
                visit.completedAt().orElse(null),
                MedicalRecordResponse.of(named),
                named.surgeries().stream().map(SurgeryResponse::of).toList(),
                visit.withoutAnesthesiaConsent()
                        .map(decision -> new WithoutAnesthesiaConsentResponse(
                                decision.decidedBy(),
                                named.usernameOf(decision.decidedBy()),
                                decision.decidedAt(),
                                decision.reason()))
                        .orElse(null),
                visit.savedVersion());
    }
}
