package com.phs.clinics.dto;

import com.phs.clinics.entity.SlotCapacity;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** The Slot Capacity of one Service Category; zero means it cannot be booked at the Clinic. */
public record ServiceCategoryCapacity(
        @NotNull UUID serviceCategoryId,
        @NotNull @Max(1_000) Integer capacity) {

    public static ServiceCategoryCapacity of(SlotCapacity slotCapacity) {
        return new ServiceCategoryCapacity(slotCapacity.serviceCategoryId(), slotCapacity.capacity());
    }

    public SlotCapacity toSlotCapacity() {
        return new SlotCapacity(serviceCategoryId, capacity);
    }
}
