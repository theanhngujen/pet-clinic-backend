package vn.phsms.catalog;

import java.util.Collection;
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
}
