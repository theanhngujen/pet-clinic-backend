package vn.phsms.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The name an Admin gives a new Service Category. */
public record CreateServiceCategoryRequest(
        @NotBlank @Size(max = 200) String name) {}
