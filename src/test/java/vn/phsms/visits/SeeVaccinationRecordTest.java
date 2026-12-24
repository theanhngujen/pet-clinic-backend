package vn.phsms.visits;

import static vn.phsms.catalog.CatalogApi.VACCINE;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createVaccine;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.requestEdit;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.catalog.CatalogApi.vaccine;
import static vn.phsms.catalog.CatalogApi.vaccineEdit;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.visits.VisitsApi.requestOwnPetVaccinations;
import static vn.phsms.visits.VisitsApi.requestPetVaccinations;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.vaccinate;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with a Customer who has the app and their dog Vàng, and two Vaccines for dogs. */
class SeeVaccinationRecordTest extends ApiTest {

    private static final Instant THREE_WEEKS_LATER = Instant.parse("2026-06-22T02:00:00Z");

    private RestTestClient admin;
    private UUID serviceId;
    private String customerPhoneNumber;
    private UUID petId;
    private String rabiesName;
    private UUID rabies;
    private UUID distemper;

    @BeforeEach
    void addPetAndVaccines() {
        admin = asFirstAdmin();
        customerPhoneNumber = uniquePhoneNumber();
        petId = addOwnPet(customer(), dog("Vàng"));
        serviceId = createService(admin, fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 250_000))
                .id();
        rabiesName = uniqueVaccineName();
        rabies =
                createVaccine(admin, vaccine(rabiesName, "DOG", 365, serviceId)).id();
        distemper = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21, serviceId))
                .id();
    }

    @Test
    void customer_sees_the_vaccinations_of_their_pet_at_every_clinic_latest_first() {
        // given
        var firstClinicName = uniqueClinicName();
        var firstClinic = createClinic(admin, firstClinicName).id();
        var firstVisit = vaccinateAtNewVisit(firstClinic, petId, rabies);
        clock.set(THREE_WEEKS_LATER);
        var secondVisit = vaccinateAtNewVisit(createUniqueClinic(), petId, distemper);

        // when
        var response = requestOwnPetVaccinations(customer(), petId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(2)
                .jsonPath("$[0].visitId")
                .isEqualTo(secondVisit.toString())
                .jsonPath("$[0].vaccineId")
                .isEqualTo(distemper.toString())
                .jsonPath("$[0].vaccinatedAt")
                .isEqualTo("2026-06-22T02:00:00Z")
                .jsonPath("$[0].nextDueDate")
                .isEqualTo("2026-07-13")
                .jsonPath("$[0].superseded")
                .isEqualTo(false)
                .jsonPath("$[1].visitId")
                .isEqualTo(firstVisit.toString())
                .jsonPath("$[1].clinicId")
                .isEqualTo(firstClinic.toString())
                .jsonPath("$[1].clinicName")
                .isEqualTo(firstClinicName)
                .jsonPath("$[1].vaccineName")
                .isEqualTo(rabiesName)
                .jsonPath("$[1].vaccinatedAt")
                .isEqualTo("2026-06-01T02:00:00Z")
                .jsonPath("$[1].nextDueDate")
                .isEqualTo("2027-06-01")
                .jsonPath("$[1].superseded")
                .isEqualTo(false);
    }

    @Test
    void later_vaccination_of_the_same_vaccine_supersedes_the_earlier_next_due_date() {
        // given
        vaccinateAtNewVisit(createUniqueClinic(), petId, distemper);
        var anotherPet = addOwnPet(customer(), dog("Mực"));
        vaccinateAtNewVisit(createUniqueClinic(), anotherPet, distemper);
        clock.set(THREE_WEEKS_LATER);

        // when
        vaccinateAtNewVisit(createUniqueClinic(), petId, distemper);

        // then
        requestOwnPetVaccinations(customer(), petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(2)
                .jsonPath("$[0].nextDueDate")
                .isEqualTo("2026-07-13")
                .jsonPath("$[0].superseded")
                .isEqualTo(false)
                .jsonPath("$[1].nextDueDate")
                .isEqualTo("2026-06-22")
                .jsonPath("$[1].superseded")
                .isEqualTo(true);
        requestOwnPetVaccinations(customer(), anotherPet)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].superseded")
                .isEqualTo(false);
    }

    @Test
    void later_change_of_the_vaccine_does_not_change_the_vaccinations_already_recorded() {
        // given
        vaccinateAtNewVisit(createUniqueClinic(), petId, rabies);

        // when
        requestEdit(admin, VACCINE, rabies, vaccineEdit("Renamed", 30, serviceId), 0)
                .expectStatus()
                .isOk();

        // then
        requestOwnPetVaccinations(customer(), petId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].vaccineName")
                .isEqualTo(rabiesName)
                .jsonPath("$[0].nextDueDate")
                .isEqualTo("2027-06-01");
    }

    @Test
    void customer_cannot_see_the_vaccinations_of_another_customers_pet() {
        // given
        var anotherCustomer = signedInAs("CUSTOMER");

        // when
        var response = requestOwnPetVaccinations(anotherCustomer, petId);

        // then
        expectRefused(response, 404, "pet-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF", "ADMIN"})
    void staff_of_every_clinic_and_admins_read_the_vaccinations_of_a_pet_at_every_clinic(String role) {
        // given
        var visit = vaccinateAtNewVisit(createUniqueClinic(), petId, rabies);
        clock.advance(Duration.ofMinutes(1));
        var visitAtAnotherClinic = vaccinateAtNewVisit(createUniqueClinic(), petId, distemper);
        var staffOfNeitherClinic = signedInAs(role);

        // when
        var response = requestPetVaccinations(staffOfNeitherClinic, petId);
        var unknownPet = requestPetVaccinations(staffOfNeitherClinic, UUID.randomUUID());

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(2)
                .jsonPath("$[0].visitId")
                .isEqualTo(visitAtAnotherClinic.toString())
                .jsonPath("$[1].visitId")
                .isEqualTo(visit.toString())
                .jsonPath("$[1].nextDueDate")
                .isEqualTo("2027-06-01");
        expectRefused(unknownPet, 404, "pet-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"mark-deceased", "mark-no-longer-owned"})
    void vaccinations_of_a_pet_that_is_no_longer_active_stay_readable(String stateChange) {
        // given
        vaccinateAtNewVisit(createUniqueClinic(), petId, rabies);
        requestMarkPet(customer(), petId, stateChange).expectStatus().isOk();

        // when
        var asCustomer = requestOwnPetVaccinations(customer(), petId);
        var asStaff = requestPetVaccinations(asNewStaffMember("VETERINARIAN"), petId);

        // then
        asCustomer.expectStatus().isOk().expectBody().jsonPath("$.length()").isEqualTo(1);
        asStaff.expectStatus().isOk().expectBody().jsonPath("$.length()").isEqualTo(1);
    }

    @Test
    void customers_and_staff_read_vaccinations_only_through_their_own_endpoint() {
        // given
        var customer = customer();
        var veterinarian = signedInAs("VETERINARIAN");

        // when
        var asStaff = requestPetVaccinations(customer, petId);
        var asCustomer = requestOwnPetVaccinations(veterinarian, petId);

        // then
        expectForbidden(asStaff);
        expectForbidden(asCustomer);
    }

    /** The Customer, signed in again: an access token expires when a test moves the clock. */
    private RestTestClient customer() {
        return signedIn(signInCustomer(customerPhoneNumber));
    }

    /** Vaccinates the Pet at a new walk-in Visit at this Clinic and returns the id of the Visit. */
    private UUID vaccinateAtNewVisit(UUID clinicId, UUID vaccinatedPetId, UUID vaccineId) {
        var veterinarian = createStaffMember("VETERINARIAN", clinicId);
        var visitId = startVisit(
                asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId), clinicId, vaccinatedPetId, veterinarian.id());
        vaccinate(signedIn(signIn(veterinarian.username(), veterinarian.password())), visitId, vaccineId);
        return visitId;
    }
}
