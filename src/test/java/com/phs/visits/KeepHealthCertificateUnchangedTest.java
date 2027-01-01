package com.phs.visits;

import static com.phs.catalog.CatalogApi.VACCINE;
import static com.phs.catalog.CatalogApi.requestEdit;
import static com.phs.catalog.CatalogApi.uniqueVaccineName;
import static com.phs.catalog.CatalogApi.vaccineEdit;
import static com.phs.clinics.ClinicsApi.requestEditClinic;
import static com.phs.clinics.ClinicsApi.uniqueClinicName;
import static com.phs.customers.CustomersApi.changePhoneNumber;
import static com.phs.customers.CustomersApi.editCustomer;
import static com.phs.customers.MicrochipsApi.correctMicrochipNumber;
import static com.phs.customers.MicrochipsApi.recordMicrochip;
import static com.phs.customers.MicrochipsApi.uniqueMicrochipNumber;
import static com.phs.customers.PetsApi.requestEditPet;
import static com.phs.customers.PetsApi.versionOf;
import static com.phs.visits.VisitsApi.recordWeight;
import static com.phs.visits.VisitsApi.requestPetHealthCertificates;
import static com.phs.visits.VisitsApi.requestRevokeHealthCertificate;
import static com.phs.visits.VisitsApi.vaccinate;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

/** Every test starts with a Health Certificate of a Pet with a Microchip and a Vaccination. */
class KeepHealthCertificateUnchangedTest extends WithVisitForHealthCertificate {

    private UUID vaccineId;
    private String issued;

    @BeforeEach
    void issueForVaccinatedPetWithMicrochip() {
        editCustomer(customerServiceStaff, customerId, "Nguyễn Thị Hoa", "5 Trần Phú, Huế");
        recordMicrochip(customerServiceStaff, petId, uniqueMicrochipNumber());
        vaccineId = createVaccineForDogs(uniqueVaccineName(), 365);
        vaccinate(veterinarian, visitId, vaccineId);
        issued = issuedJson(veterinarian, visitId);
    }

    @Test
    void later_edits_of_the_pet_and_its_microchip_change_nothing_on_the_health_certificate() {
        // given
        var edit = Map.<String, Object>of(
                "name", "Vện", "species", "CAT", "version", versionOf(customerServiceStaff, petId));

        // when
        requestEditPet(customerServiceStaff, petId, edit).expectStatus().isOk();
        correctMicrochipNumber(customerServiceStaff, petId, uniqueMicrochipNumber());

        // then
        expectUnchanged();
    }

    @Test
    void later_edits_of_the_customer_and_their_phone_number_change_nothing_on_the_health_certificate() {
        // when
        editCustomer(customerServiceStaff, customerId, "Bùi Văn Hùng", "1 Lê Lợi, Đà Nẵng");
        changePhoneNumber(customerServiceStaff, customerId, uniquePhoneNumber());

        // then
        expectUnchanged();
    }

    @Test
    void later_edit_of_the_clinic_changes_nothing_on_the_health_certificate() {
        // given
        var edit = Map.<String, Object>of(
                "name",
                uniqueClinicName(),
                "address",
                "12 Nguyen Hue, District 1, Ho Chi Minh City",
                "phone",
                "028 3822 1234",
                "version",
                clinicVersion);

        // when
        requestEditClinic(admin, clinicId, edit).expectStatus().isOk();

        // then
        expectUnchanged();
    }

    @Test
    void later_vaccinations_and_edits_of_the_vaccine_change_nothing_on_the_health_certificate() {
        // when
        requestEdit(admin, VACCINE, vaccineId, vaccineEdit("Renamed", 30, serviceId), 0)
                .expectStatus()
                .isOk();
        vaccinate(veterinarian, visitId, vaccineId);

        // then
        expectUnchanged();
    }

    @Test
    void later_correction_of_the_weight_changes_nothing_on_the_health_certificate() {
        // when
        recordWeight(customerServiceStaff, visitId, 13.1, 1);

        // then
        expectUnchanged();
    }

    @Test
    void revoking_it_changes_nothing_else_on_the_health_certificate() {
        // given
        var ofRevocation = Set.of("revokedOn", "revocationReason", "revokedBy", "revokedByUsername");
        var before = recordsWithout(ofRevocation, requestPetHealthCertificates(customerServiceStaff, petId));
        var healthCertificateId = UUID.fromString((String) before.getFirst().get("id"));

        // when
        requestRevokeHealthCertificate(veterinarian, visitId, healthCertificateId, "Wrong expiry date")
                .expectStatus()
                .isOk();

        // then
        assertThat(recordsWithout(ofRevocation, requestPetHealthCertificates(customerServiceStaff, petId)))
                .isEqualTo(before);
    }

    private void expectUnchanged() {
        requestPetHealthCertificates(customerServiceStaff, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .json("[" + issued + "]", JsonCompareMode.STRICT);
    }
}
