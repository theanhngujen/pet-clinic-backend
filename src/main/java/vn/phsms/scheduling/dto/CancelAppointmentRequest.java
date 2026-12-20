package vn.phsms.scheduling.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Why Customer Service Staff cancel an Appointment. The staff of the Clinic read the reason; the Customer does not. */
public record CancelAppointmentRequest(
        @NotBlank @Size(max = 500) String reason) {}
