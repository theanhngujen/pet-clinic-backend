package vn.phsms.catalog.dto;

import java.util.UUID;
import vn.phsms.catalog.entity.ServiceCategory;

/**
 * A Service Category as the API shows it. Customers cannot book one that is {@code bookedByStaffOnly}: they phone the
 * Clinic. {@code active} is false once it is deactivated. An edit sends back the {@code version} it is based on.
 */
public record ServiceCategoryResponse(UUID id, String name, boolean bookedByStaffOnly, boolean active, long version) {

    public static ServiceCategoryResponse of(ServiceCategory category) {
        return new ServiceCategoryResponse(
                category.id(),
                category.name(),
                category.bookedByStaffOnly(),
                category.active(),
                category.savedVersion());
    }
}
