package vn.phsms.visits;

import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestVisitsOfOwnPet;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.writeMedicalRecord;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:00 in Vietnam on Monday 1 June 2026, when a Customer with a Customer Account brings their Pet
 * to a Clinic, whose Veterinarian writes its Medical Record, Internal Note included.
 */
class ReadVisitsOfOwnPetTest extends ApiTest {

    private UUID clinicId;
    private String clinicName;
    private RestTestClient staffMember;
    private NewStaffMember veterinarian;
    private RestTestClient customer;
    private UUID petId;

    @BeforeEach
    void customerBringsTheirPet() {
        clinicName = uniqueClinicName();
        clinicId = createClinic(asFirstAdmin(), clinicName).id();
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        veterinarian = createStaffMember("VETERINARIAN", clinicId);
        customer = signedInAs("CUSTOMER");
        petId = addOwnPet(customer, dog("Vàng"));
    }

    @Test
    void customer_sees_the_date_clinic_and_diagnosis_of_each_past_visit_but_never_the_internal_note() {
        // given
        var pastVisitId = runVisit("Otitis externa");
        clock.advance(Duration.ofMinutes(10));
        startVisit(staffMember, clinicId, petId, veterinarian.id());

        // when
        var response = requestVisitsOfOwnPet(customer, petId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .json("""
                [{
                  "id": "%s",
                  "startedAt": "2026-06-01T02:00:00Z",
                  "clinicId": "%s",
                  "clinicName": "%s",
                  "diagnosis": "Otitis externa"
                }]
                """.formatted(pastVisitId, clinicId, clinicName), JsonCompareMode.STRICT);
    }

    @Test
    void customer_cannot_see_the_visits_of_another_customers_pet() {
        // given
        runVisit("Otitis externa");
        var anotherCustomer = signedInAs("CUSTOMER");

        // when
        var response = requestVisitsOfOwnPet(anotherCustomer, petId);
        var unknown = requestVisitsOfOwnPet(customer, UUID.randomUUID());

        // then
        expectRefused(response, 404, "pet-not-found");
        expectRefused(unknown, 404, "pet-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void only_customers_read_the_visits_of_their_own_pets(String role) {
        // given
        var notACustomer = signedInAs(role);

        // when
        var response = requestVisitsOfOwnPet(notACustomer, petId);

        // then
        expectForbidden(response);
    }

    /** Starts a Visit of the Pet, writes its Medical Record with this diagnosis, and completes it. */
    private UUID runVisit(String diagnosis) {
        var visitId = startVisit(staffMember, clinicId, petId, veterinarian.id());
        var weighed = recordWeight(staffMember, visitId, 4.35);
        writeMedicalRecord(
                signedIn(signIn(veterinarian.username(), veterinarian.password())), visitId, diagnosis, weighed);
        completeVisit(staffMember, visitId);
        return visitId;
    }
}
