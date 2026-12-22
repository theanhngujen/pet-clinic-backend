package vn.phsms.visits.service;

import java.util.UUID;
import vn.phsms.visits.entity.Vaccination;

/**
 * A Vaccination with the Clinic that gave it, by its current name, and whether a later Vaccination of the same Vaccine
 * superseded its Next Due Date.
 */
public record VaccinationAtClinic(Vaccination vaccination, UUID clinicId, String clinicName, boolean superseded) {}
