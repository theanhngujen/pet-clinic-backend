package vn.phsms.visits.entity;

import java.util.List;
import vn.phsms.clinics.ClinicDetails;
import vn.phsms.customers.PetToCertify;

/**
 * What a Health Certificate copies from other records when it is issued: the Pet with its Customer, the Vaccination
 * Record of the Pet, latest first, the Clinic of the Visit, and the username of the Veterinarian who issues it.
 */
public record CertifiedRecords(
        PetToCertify pet, List<Vaccination> vaccinationRecord, ClinicDetails clinic, String veterinarianUsername) {

    public CertifiedRecords {
        vaccinationRecord = List.copyOf(vaccinationRecord);
    }
}
