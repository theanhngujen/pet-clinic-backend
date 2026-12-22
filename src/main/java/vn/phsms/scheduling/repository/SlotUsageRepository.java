package vn.phsms.scheduling.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import vn.phsms.scheduling.entity.SlotUsage;

public interface SlotUsageRepository extends Repository<SlotUsage, SlotUsage.Key> {

    /** The usage of the Time Slots that start from {@code from} until before {@code until}; unused ones are omitted. */
    @Query("""
            select usage from SlotUsage usage
            where usage.key.clinicId = :clinicId
              and usage.key.serviceCategoryId = :serviceCategoryId
              and usage.key.startsAt >= :from
              and usage.key.startsAt < :until
            """)
    List<SlotUsage> findStartingWithin(UUID clinicId, UUID serviceCategoryId, LocalDateTime from, LocalDateTime until);

    /**
     * Takes one place in the Time Slot unless {@code slotCapacity} places, at least one, are taken already, and returns
     * how many it took: one or zero. The check and the change are one statement, and it waits for a concurrent one on
     * the same Time Slot to commit, so the last place is taken once.
     */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into scheduling.slot_usage as usage (clinic_id, service_category_id, starts_at, places_taken)
            values (:clinicId, :serviceCategoryId, :startsAt, 1)
            on conflict (clinic_id, service_category_id, starts_at)
            do update set places_taken = usage.places_taken + 1 where usage.places_taken < :slotCapacity
            """)
    int takePlace(UUID clinicId, UUID serviceCategoryId, LocalDateTime startsAt, int slotCapacity);

    /** Frees one place in the Time Slot. That none was ever taken there is a defect. */
    default void freePlace(UUID clinicId, UUID serviceCategoryId, LocalDateTime startsAt) {
        if (lowerPlacesTaken(clinicId, serviceCategoryId, startsAt) == 0) {
            throw new IllegalStateException("No place was taken in the Time Slot " + startsAt + " of Clinic " + clinicId
                    + " for Service Category " + serviceCategoryId);
        }
    }

    /** For {@link #freePlace} only. */
    @Modifying
    @Query("""
            update SlotUsage usage set usage.placesTaken = usage.placesTaken - 1
            where usage.key.clinicId = :clinicId
              and usage.key.serviceCategoryId = :serviceCategoryId
              and usage.key.startsAt = :startsAt
            """)
    int lowerPlacesTaken(UUID clinicId, UUID serviceCategoryId, LocalDateTime startsAt);
}
