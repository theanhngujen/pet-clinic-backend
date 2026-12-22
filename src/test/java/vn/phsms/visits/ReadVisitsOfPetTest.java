package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.createMedicine;
import static vn.phsms.catalog.CatalogApi.medicine;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.visits.VisitsApi.addAddendum;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.prescribe;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestPetVisits;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.writeMedicalRecord;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import vn.phsms.support.ApiTest;

/**
 * Every test starts with a Pet whose first Visit, at one Clinic, is completed with a Prescription and an Addendum, and
 * whose second Visit, at another Clinic a day later, is still open.
 */
class ReadVisitsOfPetTest extends ApiTest {

    private String firstClinicName;
    private String secondClinicName;
    private UUID petId;
    private String medicineName;
    private UUID firstVisitId;
    private UUID secondVisitId;

    @BeforeEach
    void petVisitsTwoClinics() {
        firstClinicName = uniqueClinicName();
        var firstClinicId = createClinic(asFirstAdmin(), firstClinicName).id();
        var firstStaffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", firstClinicId);
        var firstVeterinarian = createStaffMember("VETERINARIAN", firstClinicId);
        var signedInVeterinarian = signedIn(signIn(firstVeterinarian.username(), firstVeterinarian.password()));
        petId = addPetOfNewCustomer(firstStaffMember);
        firstVisitId = startVisit(firstStaffMember, firstClinicId, petId, firstVeterinarian.id());
        var weighed = recordWeight(firstStaffMember, firstVisitId, 4.35);
        writeMedicalRecord(signedInVeterinarian, firstVisitId, "Otitis externa", weighed);
        medicineName = "Otomax " + UUID.randomUUID();
        var earDrops =
                createMedicine(asFirstAdmin(), medicine(medicineName, 85_000)).id();
        prescribe(signedInVeterinarian, firstVisitId, earDrops, "2 drops in each ear every morning", 1);
        completeVisit(firstStaffMember, firstVisitId);
        addAddendum(signedInVeterinarian, firstVisitId, "Culture came back: yeast");

        clock.advance(Duration.ofDays(1));
        secondClinicName = uniqueClinicName();
        var secondClinicId = createClinic(asFirstAdmin(), secondClinicName).id();
        var secondStaffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", secondClinicId);
        secondVisitId = startVisit(
                secondStaffMember,
                secondClinicId,
                petId,
                createStaffMember("VETERINARIAN", secondClinicId).id());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void staff_of_any_clinic_read_the_medical_records_of_a_pet_from_every_clinic_latest_first(String role) {
        // given
        var staffOfAThirdClinic = asNewStaffMember(role);

        // when
        var response = requestPetVisits(staffOfAThirdClinic, petId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(2)
                .jsonPath("$[0].id")
                .isEqualTo(secondVisitId.toString())
                .jsonPath("$[0].state")
                .isEqualTo("OPEN")
                .jsonPath("$[0].clinicName")
                .isEqualTo(secondClinicName)
                .jsonPath("$[0].medicalRecord.diagnosis")
                .isEmpty()
                .jsonPath("$[0].medicalRecord.prescription.length()")
                .isEqualTo(0)
                .jsonPath("$[1].id")
                .isEqualTo(firstVisitId.toString())
                .jsonPath("$[1].state")
                .isEqualTo("COMPLETED")
                .jsonPath("$[1].clinicName")
                .isEqualTo(firstClinicName)
                .jsonPath("$[1].weightKg")
                .isEqualTo(4.35)
                .jsonPath("$[1].medicalRecord.diagnosis")
                .isEqualTo("Otitis externa")
                .jsonPath("$[1].medicalRecord.internalNote")
                .isEqualTo("Customer seemed unsure about the diet")
                .jsonPath("$[1].medicalRecord.prescription.length()")
                .isEqualTo(1)
                .jsonPath("$[1].medicalRecord.prescription[0].medicineName")
                .isEqualTo(medicineName)
                .jsonPath("$[1].medicalRecord.prescription[0].dosage")
                .isEqualTo("2 drops in each ear every morning")
                .jsonPath("$[1].medicalRecord.prescription[0].quantity")
                .isEqualTo(1)
                .jsonPath("$[1].medicalRecord.addenda[0].text")
                .isEqualTo("Culture came back: yeast");
    }

    @Test
    void pet_without_visits_has_an_empty_history_and_an_unknown_pet_none() {
        // given
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var withoutVisits = addPetOfNewCustomer(staffMember);

        // when
        var empty = requestPetVisits(staffMember, withoutVisits);
        var unknown = requestPetVisits(staffMember, UUID.randomUUID());

        // then
        empty.expectStatus().isOk().expectBody().json("[]", JsonCompareMode.STRICT);
        expectRefused(unknown, 404, "pet-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "CUSTOMER"})
    void only_staff_of_a_clinic_read_the_visits_of_a_pet_with_its_medical_records(String role) {
        // given
        var notStaffOfAClinic = signedInAs(role);

        // when
        var response = requestPetVisits(notStaffOfAClinic, petId);

        // then
        expectForbidden(response);
    }
}
