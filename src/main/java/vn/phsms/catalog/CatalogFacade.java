package vn.phsms.catalog;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.phsms.catalog.service.ServiceCategoryService;

/** What other modules may ask of the catalog module. */
@Service
public class CatalogFacade {

    private final ServiceCategoryService categories;

    CatalogFacade(ServiceCategoryService categories) {
        this.categories = categories;
    }

    /**
     * Checks that a record of another module may refer to these Service Categories: it fails with
     * service-category-not-found when one of them does not exist. A deactivated one is accepted.
     */
    public void requireServiceCategories(Collection<UUID> serviceCategoryIds) {
        categories.requireAll(serviceCategoryIds);
    }

    /**
     * Whether this Service Category can still be booked: false once it is deactivated. Fails with
     * service-category-not-found when there is no such Service Category.
     */
    public boolean isServiceCategoryActive(UUID serviceCategoryId) {
        return categories.get(serviceCategoryId).active();
    }

    /**
     * Checks that this Service Category can be booked: it fails with service-category-not-found when there is no such
     * Service Category, and with service-category-deactivated when it is deactivated.
     */
    public void requireActiveServiceCategory(UUID serviceCategoryId) {
        categories.get(serviceCategoryId).requireActive();
    }

    /** The current name of each of these Service Categories by its id, active or not. */
    public Map<UUID, String> serviceCategoryNames(Collection<UUID> serviceCategoryIds) {
        return categories.namesOf(serviceCategoryIds);
    }
}
