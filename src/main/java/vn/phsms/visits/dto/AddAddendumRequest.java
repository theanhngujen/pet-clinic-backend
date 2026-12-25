package vn.phsms.visits.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A note added to the locked Medical Record of a Visit, the only way to correct or extend it or a Surgery there. */
public record AddAddendumRequest(@NotBlank @Size(max = 4000) String text) {}
