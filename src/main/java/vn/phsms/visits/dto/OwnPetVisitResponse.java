package vn.phsms.visits.dto;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.service.NamedVisit;

/**
 * A past Visit of a Pet as its Customer sees it: when and where it took place, and the diagnosis, which is null when
 * none was written. It never shows the Internal Note.
 */
public record OwnPetVisitResponse(
        UUID id,
        Instant startedAt,
        UUID clinicId,
        String clinicName,
        @Nullable String diagnosis) {

    public static OwnPetVisitResponse of(NamedVisit named) {
        var visit = named.visit();
        return new OwnPetVisitResponse(
                visit.id(),
                visit.startedAt(),
                visit.clinicId(),
                named.clinicName(),
                visit.medicalRecord().diagnosis());
    }
}
