package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.createMedicine;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.medicine;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.visits.VisitsApi.addAddendum;
import static vn.phsms.visits.VisitsApi.addService;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.prescribe;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.removeService;
import static vn.phsms.visits.VisitsApi.requestOwnPetPrescriptions;
import static vn.phsms.visits.VisitsApi.requestOwnPetVisits;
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

/** Every test starts with a Customer signed in to the app with their dog Vàng, and a Clinic with its staff. */
class SeeOwnPetVisitsAndPrescriptionsTest extends ApiTest {

    private RestTestClient admin;
    private String clinicName;
    private UUID clinicId;
    private RestTestClient customerServiceStaff;
    private UUID veterinarianId;
    private RestTestClient veterinarian;
    private RestTestClient customer;
    private UUID petId;

    @BeforeEach
    void signInCustomerWithPet() {
        admin = asFirstAdmin();
        clinicName = uniqueClinicName();
        clinicId = createClinic(admin, clinicName).id();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var newVeterinarian = createStaffMember("VETERINARIAN", clinicId);
        veterinarianId = newVeterinarian.id();
        veterinarian = signedIn(signIn(newVeterinarian.username(), newVeterinarian.password()));
        customer = signedIn(signInCustomer(uniquePhoneNumber()));
        petId = addOwnPet(customer, dog("Vàng"));
    }

    @Test
    void customer_sees_the_prescriptions_of_their_pet_latest_visit_first() {
        // given
        var antibiotic = createMedicine(admin, medicine("Amoxicillin " + UUID.randomUUID(), 12_000))
                .id();
        var earDrops = createMedicine(admin, medicine("Otomax " + UUID.randomUUID(), 85_000))
                .id();
        var firstVisit = startVisit(customerServiceStaff, clinicId, petId, veterinarianId);
        prescribe(veterinarian, firstVisit, antibiotic, "1 tablet twice a day for 5 days", 10);
        recordWeight(customerServiceStaff, firstVisit, 12.5);
        completeVisit(customerServiceStaff, firstVisit);
        clock.advance(Duration.ofMinutes(5));
        var visitWithoutPrescription = startVisit(customerServiceStaff, clinicId, petId, veterinarianId);
        recordWeight(customerServiceStaff, visitWithoutPrescription, 12.5);
        completeVisit(customerServiceStaff, visitWithoutPrescription);
        clock.advance(Duration.ofMinutes(5));
        var openVisit = startVisit(customerServiceStaff, clinicId, petId, veterinarianId);
        prescribe(veterinarian, openVisit, earDrops, "2 drops in each ear every morning", 1);

        // when
        var response = requestOwnPetPrescriptions(customer, petId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(2)
                .jsonPath("$[0].visitId")
                .isEqualTo(openVisit.toString())
                .jsonPath("$[0].clinicName")
                .isEqualTo(clinicName)
                .jsonPath("$[0].medicines[0].medicineId")
                .isEqualTo(earDrops.toString())
                .jsonPath("$[0].medicines[0].dosage")
                .isEqualTo("2 drops in each ear every morning")
                .jsonPath("$[1].visitId")
                .isEqualTo(firstVisit.toString())
                .jsonPath("$[1].visitStartedAt")
                .isEqualTo("2026-06-01T02:00:00Z")
                .jsonPath("$[1].medicines.length()")
                .isEqualTo(1)
                .jsonPath("$[1].medicines[0].medicineId")
                .isEqualTo(antibiotic.toString())
                .jsonPath("$[1].medicines[0].dosage")
                .isEqualTo("1 tablet twice a day for 5 days")
                .jsonPath("$[1].medicines[0].quantity")
                .isEqualTo(10);
    }

    @Test
    void customer_sees_the_services_performed_at_each_past_visit_of_their_pet_latest_first() {
        // given
        var category = createUniqueServiceCategory();
        var examinationName = uniqueServiceName();
        var examination = createService(admin, fixedPriceService(category, examinationName, 150_000))
                .id();
        var bathName = uniqueServiceName();
        var bath = createService(admin, fixedPriceService(category, bathName, 200_000))
                .id();
        var firstVisit = startVisit(customerServiceStaff, clinicId, petId, veterinarianId);
        addService(customerServiceStaff, firstVisit, examination);
        clock.advance(Duration.ofMinutes(1));
        addService(customerServiceStaff, firstVisit, bath);
        recordWeight(customerServiceStaff, firstVisit, 12.5);
        completeVisit(customerServiceStaff, firstVisit);
        clock.advance(Duration.ofMinutes(5));
        var visitWithoutServices = startVisit(customerServiceStaff, clinicId, petId, veterinarianId);
        recordWeight(customerServiceStaff, visitWithoutServices, 12.5);
        completeVisit(customerServiceStaff, visitWithoutServices);
        clock.advance(Duration.ofMinutes(5));
        var openVisit = startVisit(customerServiceStaff, clinicId, petId, veterinarianId);
        addService(customerServiceStaff, openVisit, examination);

        // when
        var response = requestOwnPetVisits(customer, petId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(2)
                .jsonPath("$[0].id")
                .isEqualTo(visitWithoutServices.toString())
                .jsonPath("$[0].services")
                .isEmpty()
                .jsonPath("$[1].id")
                .isEqualTo(firstVisit.toString())
                .jsonPath("$[1].startedAt")
                .isEqualTo("2026-06-01T02:00:00Z")
                .jsonPath("$[1].clinicId")
                .isEqualTo(clinicId.toString())
                .jsonPath("$[1].clinicName")
                .isEqualTo(clinicName)
                .jsonPath("$[1].services.length()")
                .isEqualTo(2)
                .jsonPath("$[1].services[0].serviceName")
                .isEqualTo(examinationName)
                .jsonPath("$[1].services[1].serviceName")
                .isEqualTo(bathName);
    }

    @Test
    void customer_does_not_see_a_service_removed_from_a_past_visit() {
        // given
        var category = createUniqueServiceCategory();
        var examinationName = uniqueServiceName();
        var examination = createService(admin, fixedPriceService(category, examinationName, 150_000))
                .id();
        var bath = createService(admin, fixedPriceService(category, uniqueServiceName(), 200_000))
                .id();
        var visitId = startVisit(customerServiceStaff, clinicId, petId, veterinarianId);
        addService(customerServiceStaff, visitId, examination);
        var notDone = addService(customerServiceStaff, visitId, bath);
        removeService(customerServiceStaff, visitId, notDone.id());
        recordWeight(customerServiceStaff, visitId, 12.5);
        completeVisit(customerServiceStaff, visitId);

        // when
        var response = requestOwnPetVisits(customer, petId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].services.length()")
                .isEqualTo(1)
                .jsonPath("$[0].services[0].serviceName")
                .isEqualTo(examinationName);
    }

    @Test
    void customer_sees_the_diagnosis_of_each_past_visit_but_never_the_internal_note() {
        // given
        var diagnosed = startVisit(customerServiceStaff, clinicId, petId, veterinarianId);
        var weighed = recordWeight(customerServiceStaff, diagnosed, 12.5);
        writeMedicalRecord(veterinarian, diagnosed, "Otitis externa", weighed);
        completeVisit(customerServiceStaff, diagnosed);
        addAddendum(veterinarian, diagnosed, "Culture came back: yeast");
        clock.advance(Duration.ofMinutes(5));
        var notDiagnosed = startVisit(customerServiceStaff, clinicId, petId, veterinarianId);
        recordWeight(customerServiceStaff, notDiagnosed, 12.5);
        completeVisit(customerServiceStaff, notDiagnosed);

        // when
        var response = requestOwnPetVisits(customer, petId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .json(
                        """
                [{
                  "id": "%s",
                  "clinicId": "%s",
                  "clinicName": "%s",
                  "startedAt": "2026-06-01T02:05:00Z",
                  "completedAt": "2026-06-01T02:05:00Z",
                  "diagnosis": null,
                  "services": [],
                  "aftercare": []
                }, {
                  "id": "%s",
                  "clinicId": "%s",
                  "clinicName": "%s",
                  "startedAt": "2026-06-01T02:00:00Z",
                  "completedAt": "2026-06-01T02:00:00Z",
                  "diagnosis": "Otitis externa",
                  "services": [],
                  "aftercare": []
                }]
                """.formatted(notDiagnosed, clinicId, clinicName, diagnosed, clinicId, clinicName),
                        JsonCompareMode.STRICT);
    }

    @Test
    void customer_cannot_see_the_visits_or_prescriptions_of_another_customers_pet() {
        // given
        var anotherCustomer = signedIn(signInCustomer(uniquePhoneNumber()));

        // when
        var visits = requestOwnPetVisits(anotherCustomer, petId);
        var prescriptions = requestOwnPetPrescriptions(anotherCustomer, petId);
        var unknown = requestOwnPetVisits(customer, UUID.randomUUID());

        // then
        expectRefused(visits, 404, "pet-not-found");
        expectRefused(prescriptions, 404, "pet-not-found");
        expectRefused(unknown, 404, "pet-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER_SERVICE_STAFF"})
    void only_customers_see_their_own_pets_visits_and_prescriptions(String role) {
        // given
        var notACustomer = signedInAs(role);

        // when
        var visits = requestOwnPetVisits(notACustomer, petId);
        var prescriptions = requestOwnPetPrescriptions(notACustomer, petId);

        // then
        expectForbidden(visits);
        expectForbidden(prescriptions);
    }
}
