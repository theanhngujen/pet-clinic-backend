package com.phs.catalog.dto;

import com.phs.catalog.entity.ServiceCategory;
import java.util.UUID;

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
