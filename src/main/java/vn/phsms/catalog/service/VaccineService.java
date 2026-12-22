package vn.phsms.catalog.service;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.entity.Vaccine;
import vn.phsms.catalog.repository.VaccineRepository;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.Species;

@Service
public class VaccineService {

    private final VaccineRepository vaccines;
    private final ServiceService services;
    private final Clock clock;

    VaccineService(VaccineRepository vaccines, ServiceService services, Clock clock) {
        this.vaccines = vaccines;
        this.services = services;
        this.clock = clock;
    }

    /**
     * A new Vaccine whose Vaccinations are billed as this Service, which fails with service-not-found when it does not
     * exist and with service-deactivated when it is deactivated.
     */
    @Transactional
    public Vaccine create(String name, Species species, int nextDoseIntervalDays, UUID serviceId) {
        services.get(serviceId).requireActive();
        return vaccines.save(Vaccine.create(name, species, nextDoseIntervalDays, serviceId, clock.instant()));
    }

    /** Every Vaccine, active or not, ordered by name. */
    @Transactional(readOnly = true)
    public List<Vaccine> list() {
        return vaccines.findAllByOrderByNameAscIdAsc();
    }

    /** The Vaccine with this id; fails with vaccine-not-found when there is none. */
    @Transactional(readOnly = true)
    public Vaccine get(UUID id) {
        return vaccines.findById(id).orElseThrow(() -> notFound(id));
    }

    /**
     * Edits the Vaccine, if {@code expectedVersion} is still its version. Its Service must be active even when it stays
     * the same, as a Vaccine billed as a deactivated one cannot be given.
     */
    @Transactional
    public Vaccine edit(UUID id, String name, int nextDoseIntervalDays, UUID serviceId, long expectedVersion) {
        var vaccine = get(id);
        services.get(serviceId).requireActive();
        vaccine.edit(name, nextDoseIntervalDays, serviceId, expectedVersion);
        // Flushed now, so the returned Vaccine carries its new version.
        return vaccines.saveAndFlush(vaccine);
    }

    @Transactional
    public Vaccine deactivate(UUID id) {
        var vaccine = get(id);
        vaccine.deactivate();
        return vaccines.saveAndFlush(vaccine);
    }

    private static DomainException notFound(UUID id) {
        return new DomainException("vaccine-not-found", HttpStatus.NOT_FOUND, "No Vaccine has the id " + id);
    }
}
