package vn.phsms.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** The name an Admin gives a new Service Category, and whether only staff book it: Customers do too when left out. */
public record CreateServiceCategoryRequest(
        @NotBlank @Size(max = 200) String name, @Nullable Boolean bookedByStaffOnly) {}
