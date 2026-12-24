package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.DEACTIVATE_MEDICINE;
import static vn.phsms.catalog.CatalogApi.MEDICINE;
import static vn.phsms.catalog.CatalogApi.createMedicine;
import static vn.phsms.catalog.CatalogApi.medicine;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.requestEdit;
import static vn.phsms.catalog.CatalogApi.uniqueMedicineName;
import static vn.phsms.clinics.ClinicsApi.requestDeactivateClinic;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.prescribe;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestPrescribe;
import static vn.phsms.visits.VisitsApi.requestPrescription;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with an open walk-in Visit and a Medicine at 12,000 VND per unit. */
class WritePrescriptionTest extends ApiTest {

    private RestTestClient admin;
    private UUID clinicId;
    private RestTestClient customerServiceStaff;
    private RestTestClient veterinarian;
    private UUID visitId;
    private String medicineName;
    private UUID medicineId;

    @BeforeEach
    void startWalkInVisit() {
        admin = asFirstAdmin();
        clinicId = createUniqueClinic();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        veterinarian = asNewStaffMember("VETERINARIAN", clinicId);
        var petId = addPetOfNewCustomer(customerServiceStaff);
        visitId = startVisit(
                customerServiceStaff,
                clinicId,
                petId,
                createStaffMember("VETERINARIAN", clinicId).id());
        medicineName = uniqueMedicineName();
        medicineId = createMedicine(admin, medicine(medicineName, 12_000)).id();
    }

    @Test
    void veterinarian_writes_a_prescription_of_medicines_with_dosage_and_quantity() {
        // given
        var otherMedicineId =
                createMedicine(admin, medicine(uniqueMedicineName(), 5_000)).id();

        // when
        var response = requestPrescribe(veterinarian, visitId, medicineId, "1 tablet twice a day for 5 days", 10);
        clock.advance(Duration.ofMinutes(1));
        prescribe(veterinarian, visitId, otherMedicineId, "2 drops in each ear every morning", 1);

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.medicineId")
                .isEqualTo(medicineId.toString())
                .jsonPath("$.medicineName")
                .isEqualTo(medicineName)
                .jsonPath("$.dosage")
                .isEqualTo("1 tablet twice a day for 5 days")
                .jsonPath("$.quantity")
                .isEqualTo(10)
                .jsonPath("$.unitPrice")
                .isEqualTo(12_000);
        requestPrescription(customerServiceStaff, visitId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(2)
                .jsonPath("$[0].medicineId")
                .isEqualTo(medicineId.toString())
                .jsonPath("$[1].medicineId")
                .isEqualTo(otherMedicineId.toString())
                .jsonPath("$[1].dosage")
                .isEqualTo("2 drops in each ear every morning");
    }

    @Test
    void later_catalog_price_changes_do_not_change_the_prescribed_medicines() {
        // given
        prescribe(veterinarian, visitId, medicineId, "1 tablet twice a day for 5 days", 10);

        // when
        requestEdit(admin, MEDICINE, medicineId, medicine("Renamed", 99_000), 0)
                .expectStatus()
                .isOk();

        // then
        requestPrescription(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$[0].medicineName")
                .isEqualTo(medicineName)
                .jsonPath("$[0].unitPrice")
                .isEqualTo(12_000);
    }

    @Test
    void customer_service_staff_cannot_write_a_prescription() {
        // given
        var dosage = "1 tablet twice a day for 5 days";

        // when
        var response = requestPrescribe(customerServiceStaff, visitId, medicineId, dosage, 10);

        // then
        expectForbidden(response);
        requestPrescription(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$")
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "CUSTOMER"})
    void neither_admins_nor_customers_write_a_prescription(String role) {
        // given
        var notVeterinarian = signedInAs(role);

        // when
        var response = requestPrescribe(notVeterinarian, visitId, medicineId, "1 tablet a day", 1);

        // then
        expectForbidden(response);
    }

    @Test
    void customer_cannot_read_the_prescription_of_a_visit_as_staff_do() {
        // given
        var customer = signedInAs("CUSTOMER");

        // when
        var response = requestPrescription(customer, visitId);

        // then
        expectForbidden(response);
    }

    @Test
    void admin_reads_the_prescription_of_a_visit_at_a_deactivated_clinic() {
        // given
        prescribe(veterinarian, visitId, medicineId, "1 tablet twice a day for 5 days", 10);
        requestDeactivateClinic(admin, clinicId).expectStatus().isOk();

        // when
        var response = requestPrescription(admin, visitId);

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$[0].medicineId").isEqualTo(medicineId.toString());
    }

    @Test
    void admin_reads_the_prescriptions_of_every_clinic_as_its_staff_do() {
        // given
        prescribe(veterinarian, visitId, medicineId, "1 tablet twice a day for 5 days", 10);
        var otherClinicId = createUniqueClinic();
        var staffOfOtherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF", otherClinicId);
        var otherVisitId = startVisit(
                staffOfOtherClinic,
                otherClinicId,
                addPetOfNewCustomer(staffOfOtherClinic),
                createStaffMember("VETERINARIAN", otherClinicId).id());
        prescribe(asNewStaffMember("VETERINARIAN", otherClinicId), otherVisitId, medicineId, "1 tablet a day", 5);

        // when
        var prescription = requestPrescription(admin, visitId);
        var otherPrescription = requestPrescription(admin, otherVisitId);
        var ofUnknownVisit = requestPrescription(admin, UUID.randomUUID());

        // then
        expectSameRecords(prescription, requestPrescription(customerServiceStaff, visitId));
        expectSameRecords(otherPrescription, requestPrescription(staffOfOtherClinic, otherVisitId));
        expectRefused(ofUnknownVisit, 404, "visit-not-found");
    }

    @Test
    void deactivated_or_unknown_medicine_cannot_be_prescribed() {
        // given
        requestDeactivate(admin, DEACTIVATE_MEDICINE, medicineId).expectStatus().isOk();

        // when
        var deactivated = requestPrescribe(veterinarian, visitId, medicineId, "1 tablet a day", 1);
        var unknown = requestPrescribe(veterinarian, visitId, UUID.randomUUID(), "1 tablet a day", 1);

        // then
        expectRefused(deactivated, 409, "medicine-deactivated");
        expectRefused(unknown, 404, "medicine-not-found");
    }

    @Test
    void prescription_of_a_completed_visit_cannot_be_written() {
        // given
        recordWeight(customerServiceStaff, visitId, 4.35);
        completeVisit(customerServiceStaff, visitId);

        // when
        var response = requestPrescribe(veterinarian, visitId, medicineId, "1 tablet a day", 1);

        // then
        expectRefused(response, 409, "visit-not-open");
    }

    @Test
    void veterinarian_cannot_reach_the_prescription_of_a_visit_at_another_clinic() {
        // given
        var veterinarianOfAnotherClinic = asNewStaffMember("VETERINARIAN");

        // when
        var write = requestPrescribe(veterinarianOfAnotherClinic, visitId, medicineId, "1 tablet a day", 1);
        var read = requestPrescription(veterinarianOfAnotherClinic, visitId);

        // then
        expectRefused(write, 404, "visit-not-found");
        expectRefused(read, 404, "visit-not-found");
    }

    static Stream<Arguments> medicinesWithoutADosageOrAQuantity() {
        return Stream.of(
                Arguments.of(Map.of("dosage", "1 tablet a day", "quantity", 1)),
                Arguments.of(Map.of("medicineId", UUID.randomUUID(), "quantity", 1)),
                Arguments.of(Map.of("medicineId", UUID.randomUUID(), "dosage", " ", "quantity", 1)),
                Arguments.of(Map.of("medicineId", UUID.randomUUID(), "dosage", "x".repeat(501), "quantity", 1)),
                Arguments.of(Map.of("medicineId", UUID.randomUUID(), "dosage", "1 tablet a day")),
                Arguments.of(Map.of("medicineId", UUID.randomUUID(), "dosage", "1 tablet a day", "quantity", 0)));
    }

    @ParameterizedTest
    @MethodSource("medicinesWithoutADosageOrAQuantity")
    void prescribed_medicine_needs_a_dosage_and_a_quantity_of_one_or_more(Map<String, Object> medicine) {
        // given
        var invalid = medicine;

        // when
        var response = requestPrescribe(veterinarian, visitId, invalid);

        // then
        expectRefused(response, 400, "validation-failed");
    }
}
