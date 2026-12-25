package vn.phsms.visits.dto;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.visits.entity.SurgeryTexts;
import vn.phsms.visits.service.NamedSurgery;

/**
 * A Surgery as staff see it: who operated and when, the anesthetic, what was done ({@code description}), and the
 * aftercare for the Customer. Everything from {@code finishedAt} to {@code writtenByUsername} is null until it is
 * finished; the anesthetic and the aftercare stay null when none was written. {@code writtenBy} last wrote the texts:
 * another Veterinarian than the surgeon only when the surgeon no longer worked at the Clinic. Editing the texts sends
 * back the {@code version} it is based on.
 */
public record SurgeryResponse(
        UUID id,
        UUID visitId,
        UUID surgeonId,
        String surgeonUsername,
        Instant startedAt,
        @Nullable Instant finishedAt,
        @Nullable String anesthetic,
        @Nullable String description,
        @Nullable String aftercare,
        @Nullable UUID writtenBy,
        @Nullable String writtenByUsername,
        long version) {

    public static SurgeryResponse of(NamedSurgery named) {
        var surgery = named.surgery();
        var texts = surgery.texts();
        return new SurgeryResponse(
                surgery.id(),
                surgery.visitId(),
                surgery.surgeonId(),
                named.surgeonUsername(),
                surgery.startedAt(),
                surgery.finishedAt().orElse(null),
                texts.map(SurgeryTexts::anesthetic).orElse(null),
                texts.map(SurgeryTexts::description).orElse(null),
                texts.map(SurgeryTexts::aftercare).orElse(null),
                surgery.writtenBy().orElse(null),
                named.writtenByUsername(),
                surgery.savedVersion());
    }
}
