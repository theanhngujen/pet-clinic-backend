package vn.phsms.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The new name of a Service Category, with the {@code version} the Admin last read: renaming based on an older version
 * is refused with concurrent-modification.
 */
public record RenameServiceCategoryRequest(
        @NotBlank @Size(max = 200) String name, @NotNull Long version) {}
