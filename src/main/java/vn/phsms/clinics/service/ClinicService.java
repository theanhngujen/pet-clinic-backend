package vn.phsms.clinics.service;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.CatalogFacade;
import vn.phsms.clinics.entity.Clinic;
import vn.phsms.clinics.entity.OpeningHours;
import vn.phsms.clinics.entity.SlotCapacity;
import vn.phsms.clinics.repository.ClinicRepository;
import vn.phsms.shared.CurrentActor;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.Role;

@Service
public class ClinicService {

    private final ClinicRepository clinics;
    private final CatalogFacade catalog;
    private final CurrentActor currentActor;
    private final Clock clock;

    ClinicService(ClinicRepository clinics, CatalogFacade catalog, CurrentActor currentActor, Clock clock) {
        this.clinics = clinics;
        this.catalog = catalog;
        this.currentActor = currentActor;
        this.clock = clock;
    }

    @Transactional
    public Clinic create(String name, String address, String phone) {
        return clinics.save(Clinic.create(name, address, phone, clock.instant()));
    }

    /** The Clinics the current actor may pick from, ordered by name: a Customer sees only the active ones. */
    @Transactional(readOnly = true)
    public List<Clinic> list() {
        return currentActor.get().role() == Role.CUSTOMER
                ? clinics.findAllByActiveTrueOrderByNameAscIdAsc()
                : clinics.findAllByOrderByNameAscIdAsc();
    }

    /** The Clinic with this id; fails with clinic-not-found when there is none. */
    @Transactional(readOnly = true)
    public Clinic get(UUID id) {
        return clinics.findById(id).orElseThrow(() -> clinicNotFound(id));
    }

    /** The name of each of these Clinics by its id. */
    @Transactional(readOnly = true)
    public Map<UUID, String> namesOf(Collection<UUID> ids) {
        return clinics.findAllById(ids).stream().collect(Collectors.toMap(Clinic::id, Clinic::name));
    }

    /** Replaces the details of the Clinic, if {@code expectedVersion} is still its version. */
    @Transactional
    public Clinic edit(UUID id, String name, String address, String phone, long expectedVersion) {
        var clinic = get(id);
        clinic.edit(name, address, phone, expectedVersion);
        // Flushed now, so the returned Clinic carries its new version.
        return clinics.saveAndFlush(clinic);
    }

    /** The Clinic with this id and its Opening Hours; fails with clinic-not-found when there is none. */
    @Transactional(readOnly = true)
    public Clinic getWithOpeningHours(UUID id) {
        return clinics.findWithOpeningHoursById(id).orElseThrow(() -> clinicNotFound(id));
    }

    /**
     * Replaces the Opening Hours of the Clinic, if {@code expectedVersion} is still its version: the given days are
     * open, every other day of the week is closed.
     */
    @Transactional
    public Clinic setOpeningHours(UUID id, Collection<OpeningHours> days, long expectedVersion) {
        var clinic = getWithOpeningHours(id);
        clinic.replaceOpeningHours(days, expectedVersion);
        // Flushed now, so the returned Clinic carries its new version.
        return clinics.saveAndFlush(clinic);
    }

    /** The Clinic with this id and its Slot Capacities; fails with clinic-not-found when there is none. */
    @Transactional(readOnly = true)
    public Clinic getWithSlotCapacities(UUID id) {
        return clinics.findWithSlotCapacitiesById(id).orElseThrow(() -> clinicNotFound(id));
    }

    /**
     * Replaces the Slot Capacities of the Clinic, if {@code expectedVersion} is still its version: every Service
     * Category left out cannot be booked there. Fails as {@link CatalogFacade#requireServiceCategories} does when one
     * does not exist.
     */
    @Transactional
    public Clinic setSlotCapacities(UUID id, Collection<SlotCapacity> capacities, long expectedVersion) {
        var clinic = getWithSlotCapacities(id);
        catalog.requireServiceCategories(
                capacities.stream().map(SlotCapacity::serviceCategoryId).toList());
        clinic.replaceSlotCapacities(capacities, expectedVersion);
        // Flushed now, so the returned Clinic carries its new version.
        return clinics.saveAndFlush(clinic);
    }

    @Transactional
    public Clinic deactivate(UUID id) {
        var clinic = get(id);
        clinic.deactivate();
        return clinics.saveAndFlush(clinic);
    }

    private static DomainException clinicNotFound(UUID id) {
        return new DomainException("clinic-not-found", HttpStatus.NOT_FOUND, "No Clinic has the id " + id);
    }
}
