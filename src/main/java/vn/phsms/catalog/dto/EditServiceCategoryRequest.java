package vn.phsms.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A Service Category as an Admin edits it, with the {@code version} the Admin last read: an edit based on an older
 * version is refused with concurrent-modification. {@code bookedByStaffOnly} is required, so that a new name never
 * opens the booking to Customers by leaving it out.
 */
public record EditServiceCategoryRequest(
        @NotBlank @Size(max = 200) String name,
        @NotNull Boolean bookedByStaffOnly,
        @NotNull Long version) {}
