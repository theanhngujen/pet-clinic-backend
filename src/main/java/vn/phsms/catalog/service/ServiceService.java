package vn.phsms.catalog.service;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.entity.Service;
import vn.phsms.catalog.entity.WeightTier;
import vn.phsms.catalog.repository.ServiceRepository;
import vn.phsms.shared.DomainException;

/** The Services of the price list. Annotated by its full name, as the glossary's Service is the entity. */
@org.springframework.stereotype.Service
public class ServiceService {

    private final ServiceRepository services;
    private final ServiceCategoryService categories;
    private final Clock clock;

    ServiceService(ServiceRepository services, ServiceCategoryService categories, Clock clock) {
        this.services = services;
        this.categories = categories;
        this.clock = clock;
    }

    /**
     * A new Service in this Service Category. Fails as {@link ServiceCategoryService#get},
     * {@link vn.phsms.catalog.entity.ServiceCategory#requireActive} and {@link Service#create} do.
     */
    @Transactional
    public Service create(
            UUID serviceCategoryId,
            String name,
            @Nullable Long price,
            List<WeightTier> weightTiers,
            boolean requiresAnesthesia) {
        categories.get(serviceCategoryId).requireActive();
        return services.save(
                Service.create(serviceCategoryId, name, price, weightTiers, requiresAnesthesia, clock.instant()));
    }

    /** Every Service, active or not, ordered by name. */
    @Transactional(readOnly = true)
    public List<Service> list() {
        return services.findAllByOrderByNameAscIdAsc();
    }

    /** The Service with this id; fails with service-not-found when there is none. */
    @Transactional(readOnly = true)
    public Service get(UUID id) {
        return services.findById(id).orElseThrow(() -> notFound(id));
    }

    /**
     * Edits the Service, if {@code expectedVersion} is still its version. A Service may stay in its Service Category
     * once that is deactivated, but may not move into a deactivated one.
     */
    @Transactional
    public Service edit(
            UUID id,
            UUID serviceCategoryId,
            String name,
            @Nullable Long price,
            List<WeightTier> weightTiers,
            boolean requiresAnesthesia,
            long expectedVersion) {
        var service = get(id);
        if (!service.serviceCategoryId().equals(serviceCategoryId)) {
            categories.get(serviceCategoryId).requireActive();
        }
        service.edit(serviceCategoryId, name, price, weightTiers, requiresAnesthesia, expectedVersion);
        // Flushed now, so the returned Service carries its new version.
        return services.saveAndFlush(service);
    }

    @Transactional
    public Service deactivate(UUID id) {
        var service = get(id);
        service.deactivate();
        return services.saveAndFlush(service);
    }

    private static DomainException notFound(UUID id) {
        return new DomainException("service-not-found", HttpStatus.NOT_FOUND, "No Service has the id " + id);
    }
}
