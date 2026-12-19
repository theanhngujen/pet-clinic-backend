package vn.phsms.clinics.entity;

import jakarta.persistence.Embeddable;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.DomainException;

/**
 * The maximum number of Appointments of one Service Category that a Clinic accepts in one Time Slot. Zero means the
 * Service Category cannot be booked at the Clinic.
 */
@Embeddable
public record SlotCapacity(UUID serviceCategoryId, int capacity) {

    /** Fails with negative-slot-capacity when the capacity is below zero. */
    public SlotCapacity {
        if (capacity < 0) {
            throw new DomainException(
                    "negative-slot-capacity",
                    HttpStatus.BAD_REQUEST,
                    "The Slot Capacity of the Service Category " + serviceCategoryId + " must be zero or more");
        }
    }
}
