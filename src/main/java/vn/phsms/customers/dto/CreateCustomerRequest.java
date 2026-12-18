package vn.phsms.customers.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * The Customer that Customer Service Staff create for someone who phones or walks in: a name and a phone number, in any
 * common format, which identifies them at every Clinic.
 */
public record CreateCustomerRequest(
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 32) String phoneNumber) {}
