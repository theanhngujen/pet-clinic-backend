package vn.phsms.clinics.dto;

import java.util.List;
import java.util.UUID;
import vn.phsms.clinics.entity.Clinic;

/**
 * The Slot Capacities of a Clinic; a Service Category that is not listed cannot be booked there. Setting them sends
 * back the Clinic's {@code version}, which changing them increases.
 */
public record SlotCapacitiesResponse(UUID clinicId, List<ServiceCategoryCapacity> slotCapacities, long version) {

    public static SlotCapacitiesResponse of(Clinic clinic) {
        return new SlotCapacitiesResponse(
                clinic.id(),
                clinic.slotCapacities().stream()
                        .map(ServiceCategoryCapacity::of)
                        .toList(),
                clinic.savedVersion());
    }
}
