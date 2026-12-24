package vn.phsms.catalog.service;

import java.time.Clock;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.entity.ServiceCategory;
import vn.phsms.catalog.repository.ServiceCategoryRepository;
import vn.phsms.shared.DomainException;

@Service
public class ServiceCategoryService {

    private final ServiceCategoryRepository categories;
    private final Clock clock;

    ServiceCategoryService(ServiceCategoryRepository categories, Clock clock) {
        this.categories = categories;
        this.clock = clock;
    }

    @Transactional
    public ServiceCategory create(String name, boolean bookedByStaffOnly) {
        return categories.save(ServiceCategory.create(name, bookedByStaffOnly, clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<ServiceCategory> list() {
        return categories.findAllByOrderByNameAscIdAsc();
    }

    /** The Service Category with this id; fails with service-category-not-found when there is none. */
    @Transactional(readOnly = true)
    public ServiceCategory get(UUID id) {
        return categories.findById(id).orElseThrow(() -> notFound(id));
    }

    /** The name of each of these Service Categories by its id. */
    @Transactional(readOnly = true)
    public Map<UUID, String> namesOf(Collection<UUID> ids) {
        return categories.findAllById(ids).stream()
                .collect(Collectors.toMap(ServiceCategory::id, ServiceCategory::name));
    }

    /** Fails with service-category-not-found unless every one of these Service Categories exists. */
    @Transactional(readOnly = true)
    public void requireAll(Collection<UUID> ids) {
        var missing = new HashSet<>(ids);
        categories.findAllById(ids).forEach(category -> missing.remove(category.id()));
        missing.stream().findFirst().ifPresent(id -> {
            throw notFound(id);
        });
    }

    /** Edits the Service Category, if {@code expectedVersion} is still its version. */
    @Transactional
    public ServiceCategory edit(UUID id, String name, boolean bookedByStaffOnly, long expectedVersion) {
        var category = get(id);
        category.edit(name, bookedByStaffOnly, expectedVersion);
        // Flushed now, so the returned Service Category carries its new version.
        return categories.saveAndFlush(category);
    }

    @Transactional
    public ServiceCategory deactivate(UUID id) {
        var category = get(id);
        category.deactivate();
        return categories.saveAndFlush(category);
    }

    private static DomainException notFound(UUID id) {
        return new DomainException(
                "service-category-not-found", HttpStatus.NOT_FOUND, "No Service Category has the id " + id);
    }
}
