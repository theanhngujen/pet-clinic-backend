package vn.phsms.visits.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.entity.Surgery;
import vn.phsms.visits.entity.SurgeryTexts;
import vn.phsms.visits.service.OwnPetHistoryService.PastVisit;

/**
 * A completed Visit of a Pet as its Customer sees it: when it was, at which Clinic, the diagnosis, which is null when
 * none was written, the Services performed, with the names they had then, and the aftercare of each Surgery that has
 * some, in the order the Surgeries were started. It never shows the Internal Note, the anesthetic, or what was done at
 * a Surgery.
 */
public record PastVisitResponse(
        UUID id,
        UUID clinicId,
        String clinicName,
        Instant startedAt,
        Instant completedAt,
        @Nullable String diagnosis,
        List<PerformedService> services,
        List<Aftercare> aftercare) {

    public static PastVisitResponse of(PastVisit past) {
        var visit = past.visit();
        return new PastVisitResponse(
                visit.id(),
                visit.clinicId(),
                past.clinicName(),
                visit.startedAt(),
                visit.completedAt().orElseThrow(),
                visit.medicalRecord().diagnosis(),
                past.servicesPerformed().stream()
                        .map(performed -> new PerformedService(performed.serviceId(), performed.serviceName()))
                        .toList(),
                past.surgeries().stream().flatMap(Aftercare::of).toList());
    }

    /** A Service performed at the Visit. */
    public record PerformedService(UUID serviceId, String serviceName) {}

    /** What the Customer does at home after a Surgery, which its start tells apart from another one of the Visit. */
    public record Aftercare(UUID surgeryId, Instant surgeryStartedAt, String text) {

        /** Empty for a Surgery without aftercare. */
        private static Stream<Aftercare> of(Surgery surgery) {
            return surgery.texts().map(SurgeryTexts::aftercare).stream()
                    .map(text -> new Aftercare(surgery.id(), surgery.startedAt(), text));
        }
    }
}
