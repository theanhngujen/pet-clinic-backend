package vn.phsms.customers.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * The Microchip a Pet carries: its number, and where and when it was implanted: at a Visit of the chain, or elsewhere,
 * on a date that may not be known.
 */
@Embeddable
public class Microchip {

    @Column(name = "microchip_number")
    private String number;

    @Column(name = "microchip_implanted_on")
    private @Nullable LocalDate implantedOn;

    @Column(name = "microchip_visit_id")
    private @Nullable UUID visitId;

    @Column(name = "microchip_clinic_id")
    private @Nullable UUID clinicId;

    protected Microchip() {
        // For JPA.
    }

    private Microchip(
            MicrochipNumber number, @Nullable LocalDate implantedOn, @Nullable UUID visitId, @Nullable UUID clinicId) {
        this.number = number.digits();
        this.implantedOn = implantedOn;
        this.visitId = visitId;
        this.clinicId = clinicId;
    }

    /** One that was implanted elsewhere, on this date if it is known. Only {@link Pet} records one. */
    static Microchip implantedElsewhere(MicrochipNumber number, @Nullable LocalDate implantedOn) {
        return new Microchip(number, implantedOn, null, null);
    }

    /** One implanted on this date at this Visit of this Clinic. Only {@link Pet} records one. */
    static Microchip implantedAtVisit(MicrochipNumber number, LocalDate implantedOn, UUID visitId, UUID clinicId) {
        return new Microchip(number, implantedOn, visitId, clinicId);
    }

    /** The same Microchip with its correct number; everything else about it stays. */
    Microchip withNumber(MicrochipNumber correctNumber) {
        return new Microchip(correctNumber, implantedOn, visitId, clinicId);
    }

    /** Never logged. */
    public MicrochipNumber number() {
        return new MicrochipNumber(number);
    }

    /** Local date in Asia/Ho_Chi_Minh; empty when it is not known. */
    public Optional<LocalDate> implantedOn() {
        return Optional.ofNullable(implantedOn);
    }

    /** The Visit it was implanted at; empty when it was implanted elsewhere. */
    public Optional<UUID> visitId() {
        return Optional.ofNullable(visitId);
    }

    /** The Clinic of the Visit it was implanted at; empty when it was implanted elsewhere. */
    public Optional<UUID> clinicId() {
        return Optional.ofNullable(clinicId);
    }
}
