package vn.phsms.visits.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import vn.phsms.catalog.PricedMedicine;

/**
 * A line of the Prescription a Veterinarian writes at a Visit: a Medicine of the catalog, how the Customer gives it to
 * the Pet, and how many units the Clinic dispenses. It keeps the name and the unit price the Medicine had then, so a
 * later change of the catalog leaves it as it is. It never changes.
 */
@Entity
@Table(schema = "visits", name = "prescribed_medicine")
public class PrescribedMedicine {

    @Id
    private UUID id;

    private UUID visitId;

    private UUID medicineId;

    private String medicineName;

    private String dosage;

    private int quantity;

    private long unitPrice;

    private UUID prescribedBy;

    private Instant prescribedAt;

    protected PrescribedMedicine() {
        // For JPA.
    }

    /** Only {@link Visit} prescribes one. */
    PrescribedMedicine(
            UUID visitId,
            PricedMedicine medicine,
            String dosage,
            int quantity,
            UUID prescribedBy,
            Instant prescribedAt) {
        this.id = UUID.randomUUID();
        this.visitId = visitId;
        this.medicineId = medicine.medicineId();
        this.medicineName = medicine.name();
        this.dosage = dosage;
        this.quantity = quantity;
        this.unitPrice = medicine.unitPrice();
        this.prescribedBy = prescribedBy;
        this.prescribedAt = prescribedAt;
    }

    public UUID id() {
        return id;
    }

    public UUID visitId() {
        return visitId;
    }

    public UUID medicineId() {
        return medicineId;
    }

    /** The name the Medicine had when it was prescribed. */
    public String medicineName() {
        return medicineName;
    }

    public String dosage() {
        return dosage;
    }

    /** The units dispensed. */
    public int quantity() {
        return quantity;
    }

    /** In whole VND, what a unit cost when it was prescribed. */
    public long unitPrice() {
        return unitPrice;
    }

    public Instant prescribedAt() {
        return prescribedAt;
    }
}
