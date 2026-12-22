package vn.phsms.visits.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.service.OwnPetHistoryService.PastVisit;

/**
 * A completed Visit of a Pet as its Customer sees it: when it was, at which Clinic, the diagnosis, which is null when
 * none was written, and the Services performed, with the names they had then. It never shows the Internal Note.
 */
public record PastVisitResponse(
        UUID id,
        UUID clinicId,
        String clinicName,
        Instant startedAt,
        Instant completedAt,
        @Nullable String diagnosis,
        List<PerformedService> services) {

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
                        .toList());
    }

    /** A Service performed at the Visit. */
    public record PerformedService(UUID serviceId, String serviceName) {}
}
