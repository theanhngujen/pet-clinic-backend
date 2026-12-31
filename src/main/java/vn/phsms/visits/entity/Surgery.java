package vn.phsms.visits.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.DomainException;

/**
 * One operation on a Pet during a Visit. It is started by the Veterinarian who operates, its surgeon, and finished with
 * the anesthetic, what was done, and the aftercare. The surgeon writes these texts; another Veterinarian of the Clinic
 * does only when the surgeon no longer works there.
 */
@Entity
@Table(schema = "visits", name = "surgery")
public class Surgery {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private UUID visitId;

    private UUID surgeonId;

    private Instant startedAt;

    private @Nullable Instant finishedAt;

    private @Nullable String anesthetic;

    private @Nullable String description;

    private @Nullable String aftercare;

    private @Nullable UUID writtenBy;

    protected Surgery() {
        // For JPA.
    }

    /** Only {@link Visit} starts one, while it is open. */
    Surgery(UUID visitId, UUID surgeonId, Instant startedAt) {
        this.id = UUID.randomUUID();
        this.visitId = visitId;
        this.surgeonId = surgeonId;
        this.startedAt = startedAt;
    }

    /**
     * Finishes it now with these texts. Fails with not-surgeon for another Veterinarian than the surgeon while the
     * surgeon works at the Clinic, and with surgery-already-finished. Only {@link Visit} finishes one, while it is
     * open.
     */
    void finish(SurgeryTexts texts, UUID veterinarianId, boolean surgeonWorksAtClinic, Instant now) {
        requireWriter(veterinarianId, surgeonWorksAtClinic);
        if (isFinished()) {
            throw new DomainException(
                    "surgery-already-finished", HttpStatus.CONFLICT, "The Surgery " + id + " is already finished");
        }
        this.finishedAt = now;
        write(texts, veterinarianId);
    }

    /**
     * Replaces its texts, provided the edit is based on the version that is stored; otherwise another change came first
     * and this one fails with concurrent-modification. Fails with not-surgeon as {@link #finish} does, and with
     * surgery-not-finished before it is finished. Only {@link Visit} edits one, while it is open.
     */
    void edit(SurgeryTexts texts, UUID veterinarianId, boolean surgeonWorksAtClinic, long expectedVersion) {
        requireWriter(veterinarianId, surgeonWorksAtClinic);
        if (!isFinished()) {
            throw new DomainException(
                    "surgery-not-finished",
                    HttpStatus.CONFLICT,
                    "The Surgery " + id + " has no texts to edit before it is finished");
        }
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        write(texts, veterinarianId);
    }

    private void requireWriter(UUID veterinarianId, boolean surgeonWorksAtClinic) {
        if (surgeonWorksAtClinic && !veterinarianId.equals(surgeonId)) {
            throw new DomainException(
                    "not-surgeon",
                    HttpStatus.FORBIDDEN,
                    "Only its surgeon writes the Surgery " + id + " while they work at the Clinic");
        }
    }

    private void write(SurgeryTexts texts, UUID veterinarianId) {
        this.anesthetic = texts.anesthetic();
        this.description = texts.description();
        this.aftercare = texts.aftercare();
        this.writtenBy = veterinarianId;
    }

    public UUID id() {
        return id;
    }

    public UUID visitId() {
        return visitId;
    }

    /** The Veterinarian who operates. */
    public UUID surgeonId() {
        return surgeonId;
    }

    public Instant startedAt() {
        return startedAt;
    }

    /** Empty until it is finished. */
    public Optional<Instant> finishedAt() {
        return Optional.ofNullable(finishedAt);
    }

    boolean isFinished() {
        return finishedAt != null;
    }

    /** What the Veterinarian wrote about it; empty until it is finished. */
    public Optional<SurgeryTexts> texts() {
        return Optional.ofNullable(description).map(written -> new SurgeryTexts(anesthetic, written, aftercare));
    }

    /**
     * The Veterinarian who last wrote its texts: another one than the surgeon only when the surgeon no longer worked at
     * the Clinic. Empty until it is finished.
     */
    public Optional<UUID> writtenBy() {
        return Optional.ofNullable(writtenBy);
    }

    /** Its surgeon, and the Veterinarian who last wrote its texts, if any. */
    public Stream<UUID> veterinarianIds() {
        return Stream.concat(Stream.of(surgeonId), Stream.ofNullable(writtenBy));
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Surgery has a version once it is saved");
    }
}
