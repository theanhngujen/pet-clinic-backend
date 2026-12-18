package vn.phsms.clinics.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/** The date an Admin makes a Closure Day of a Clinic, such as {@code 2027-01-01}. */
public record AddClosureDayRequest(@NotNull LocalDate date) {}
