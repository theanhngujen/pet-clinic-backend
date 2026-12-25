package vn.phsms.customers.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** The Microchip a Pet carries: its number, and the date it was implanted when that is known. */
@Embeddable
public class Microchip {

    @Column(name = "microchip_number")
    private String number;

    @Column(name = "microchip_implanted_on")
    private @Nullable LocalDate implantedOn;

    protected Microchip() {
        // For JPA.
    }

    /** Only {@link Pet} records one. */
    Microchip(MicrochipNumber number, @Nullable LocalDate implantedOn) {
        this.number = number.digits();
        this.implantedOn = implantedOn;
    }

    /** The same Microchip with its correct number; everything else about it stays. */
    Microchip withNumber(MicrochipNumber correctNumber) {
        return new Microchip(correctNumber, implantedOn);
    }

    /** Never logged. */
    public MicrochipNumber number() {
        return new MicrochipNumber(number);
    }

    /** Local date in Asia/Ho_Chi_Minh; empty when it is not known. */
    public Optional<LocalDate> implantedOn() {
        return Optional.ofNullable(implantedOn);
    }
}
