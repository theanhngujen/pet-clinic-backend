package vn.phsms.clinics.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import vn.phsms.clinics.entity.SlotCapacity;

/**
 * The Slot Capacity of each Service Category at a Clinic, with the Clinic's {@code version} the Admin last read. Every
 * Service Category left out cannot be booked there.
 */
public record SetSlotCapacitiesRequest(
        @NotNull List<@NotNull @Valid ServiceCategoryCapacity> slotCapacities,
        @NotNull Long version) {

    public List<SlotCapacity> toSlotCapacities() {
        return slotCapacities.stream()
                .map(ServiceCategoryCapacity::toSlotCapacity)
                .toList();
    }
}
