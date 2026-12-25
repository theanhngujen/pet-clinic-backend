package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.VACCINE;
import static vn.phsms.catalog.CatalogApi.requestEdit;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.catalog.CatalogApi.vaccineEdit;
import static vn.phsms.clinics.ClinicsApi.requestEditClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.customers.CustomersApi.changePhoneNumber;
import static vn.phsms.customers.CustomersApi.editCustomer;
import static vn.phsms.customers.MicrochipsApi.correctMicrochipNumber;
import static vn.phsms.customers.MicrochipsApi.recordMicrochip;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.customers.PetsApi.requestEditPet;
import static vn.phsms.customers.PetsApi.versionOf;
import static vn.phsms.visits.VisitsApi.healthCertificate;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestIssueHealthCertificate;
import static vn.phsms.visits.VisitsApi.requestPetHealthCertificates;
import static vn.phsms.visits.VisitsApi.vaccinate;

import java.util.Map;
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
        issued = requestIssueHealthCertificate(veterinarian, visitId, healthCertificate("2026-06-11"))
                .expectStatus()
                .isCreated()
                .returnResult(String.class)
                .getResponseBody();
    }

    @Test
    void later_edits_of_the_pet_and_its_microchip_change_nothing_on_it() {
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
    void later_edits_of_the_customer_and_their_phone_number_change_nothing_on_it() {
        // when
        editCustomer(customerServiceStaff, customerId, "Bùi Văn Hùng", "1 Lê Lợi, Đà Nẵng");
        changePhoneNumber(customerServiceStaff, customerId, uniquePhoneNumber());

        // then
        expectUnchanged();
    }

    @Test
    void later_edit_of_the_clinic_changes_nothing_on_it() {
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
    void later_vaccinations_and_edits_of_the_vaccine_change_nothing_on_it() {
        // when
        requestEdit(admin, VACCINE, vaccineId, vaccineEdit("Renamed", 30, serviceId), 0)
                .expectStatus()
                .isOk();
        vaccinate(veterinarian, visitId, vaccineId);

        // then
        expectUnchanged();
    }

    @Test
    void later_correction_of_the_weight_changes_nothing_on_it() {
        // when
        recordWeight(customerServiceStaff, visitId, 13.1, 1);

        // then
        expectUnchanged();
    }

    private void expectUnchanged() {
        requestPetHealthCertificates(customerServiceStaff, petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .json("[" + issued + "]", JsonCompareMode.STRICT);
    }
}
