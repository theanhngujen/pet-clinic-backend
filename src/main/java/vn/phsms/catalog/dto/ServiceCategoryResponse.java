package vn.phsms.catalog.dto;

import java.util.UUID;
import vn.phsms.catalog.entity.ServiceCategory;

/**
 * A Service Category as the API shows it; {@code active} is false once it is deactivated. Renaming it sends back the
 * {@code version} the new name is based on.
 */
public record ServiceCategoryResponse(UUID id, String name, boolean active, long version) {

    public static ServiceCategoryResponse of(ServiceCategory category) {
        return new ServiceCategoryResponse(category.id(), category.name(), category.active(), category.savedVersion());
    }
}
