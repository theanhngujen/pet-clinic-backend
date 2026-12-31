package vn.phsms.visits;

import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.DEACTIVATE_SERVICE;
import static vn.phsms.catalog.CatalogApi.DEACTIVATE_VACCINE;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createVaccine;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.requestDeactivate;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.catalog.CatalogApi.vaccine;
import static vn.phsms.catalog.CatalogApi.weightTier;
import static vn.phsms.catalog.CatalogApi.weightTierFrom;
import static vn.phsms.catalog.CatalogApi.weightTieredService;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestPetVaccinations;
import static vn.phsms.visits.VisitsApi.requestRecordWeight;
import static vn.phsms.visits.VisitsApi.requestServicesPerformed;
import static vn.phsms.visits.VisitsApi.requestVaccinate;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with an open walk-in Visit of a dog, and a Vaccine for dogs billed as a Service. */
class RecordVaccinationTest extends ApiTest {

    private RestTestClient admin;
    private UUID clinicId;
    private RestTestClient customerServiceStaff;
    private RestTestClient veterinarian;
    private UUID petId;
    private UUID visitId;
    private String serviceName;
    private UUID serviceId;
    private String vaccineName;
    private UUID vaccineId;

    @BeforeEach
    void startWalkInVisit() {
        admin = asFirstAdmin();
        clinicId = createUniqueClinic();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var newVeterinarian = createStaffMember("VETERINARIAN", clinicId);
        veterinarian = signedIn(signIn(newVeterinarian.username(), newVeterinarian.password()));
        petId = addPetOfNewCustomer(customerServiceStaff);
        visitId = startVisit(customerServiceStaff, clinicId, petId, newVeterinarian.id());
        serviceName = uniqueServiceName();
        serviceId = createService(admin, fixedPriceService(createUniqueServiceCategory(), serviceName, 250_000))
                .id();
        vaccineName = uniqueVaccineName();
        vaccineId =
                createVaccine(admin, vaccine(vaccineName, "DOG", 21, serviceId)).id();
    }

    @Test
    void veterinarian_records_a_vaccination_whose_next_due_date_defaults_from_the_interval_of_the_vaccine() {
        // when
        var response = requestVaccinate(veterinarian, visitId, vaccineId);

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.id")
                .isNotEmpty()
                .jsonPath("$.visitId")
                .isEqualTo(visitId.toString())
                .jsonPath("$.clinicId")
                .isEqualTo(clinicId.toString())
                .jsonPath("$.vaccineId")
                .isEqualTo(vaccineId.toString())
                .jsonPath("$.vaccineName")
                .isEqualTo(vaccineName)
                .jsonPath("$.vaccinatedAt")
                .isEqualTo("2026-06-01T02:00:00Z")
                .jsonPath("$.nextDueDate")
                .isEqualTo("2026-06-22")
                .jsonPath("$.superseded")
                .isEqualTo(false);
    }

    @Test
    void vaccination_adds_the_service_of_its_vaccine_to_the_visit_at_the_current_price() {
        // when
        var response = requestVaccinate(veterinarian, visitId, vaccineId);

        // then
        response.expectStatus().isCreated();
        requestServicesPerformed(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].serviceId")
                .isEqualTo(serviceId.toString())
                .jsonPath("$[0].serviceName")
                .isEqualTo(serviceName)
                .jsonPath("$[0].price")
                .isEqualTo(250_000);
    }

    @Test
    void next_due_date_counts_from_the_local_date_in_vietnam() {
        // given
        clock.set(Instant.parse("2026-06-01T17:30:00Z"));
        var veterinarianAfterMidnight = asNewStaffMember("VETERINARIAN", clinicId);

        // when
        var response = requestVaccinate(veterinarianAfterMidnight, visitId, vaccineId);

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.nextDueDate")
                .isEqualTo("2026-06-23");
    }

    @Test
    void veterinarian_overrides_the_next_due_date() {
        // given
        Map<String, Object> vaccination = Map.of("vaccineId", vaccineId, "nextDueDate", "2026-06-15");

        // when
        var response = requestVaccinate(veterinarian, visitId, vaccination);

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.nextDueDate")
                .isEqualTo("2026-06-15");
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-06-01", "2026-05-31"})
    void next_due_date_that_is_not_after_the_vaccination_is_refused(String nextDueDate) {
        // given
        Map<String, Object> vaccination = Map.of("vaccineId", vaccineId, "nextDueDate", nextDueDate);

        // when
        var response = requestVaccinate(veterinarian, visitId, vaccination);

        // then
        expectRefused(response, 400, "next-due-date-not-after-vaccination");
        expectNoServicePerformed();
    }

    @Test
    void vaccine_for_the_other_species_is_refused() {
        // given
        var catVaccine = createVaccine(admin, vaccine(uniqueVaccineName(), "CAT", 21, serviceId))
                .id();

        // when
        var response = requestVaccinate(veterinarian, visitId, catVaccine);

        // then
        expectRefused(response, 409, "vaccine-for-other-species");
        expectNoServicePerformed();
    }

    @Test
    void deactivated_or_unknown_vaccine_cannot_be_given() {
        // given
        requestDeactivate(admin, DEACTIVATE_VACCINE, vaccineId).expectStatus().isOk();

        // when
        var deactivated = requestVaccinate(veterinarian, visitId, vaccineId);
        var unknown = requestVaccinate(veterinarian, visitId, UUID.randomUUID());

        // then
        expectRefused(deactivated, 409, "vaccine-deactivated");
        expectRefused(unknown, 404, "vaccine-not-found");
        expectNoServicePerformed();
    }

    @Test
    void vaccine_whose_service_is_deactivated_cannot_be_given() {
        // given
        requestDeactivate(admin, DEACTIVATE_SERVICE, serviceId).expectStatus().isOk();

        // when
        var response = requestVaccinate(veterinarian, visitId, vaccineId);

        // then
        expectRefused(response, 409, "service-deactivated");
    }

    @Test
    void vaccine_billed_by_weight_tier_cannot_be_given_before_the_weight_is_recorded() {
        // given
        var vaccineBilledByWeight = createVaccineBilledByWeight();

        // when
        var response = requestVaccinate(veterinarian, visitId, vaccineBilledByWeight);

        // then
        expectRefused(response, 409, "weight-not-recorded");
        requestPetVaccinations(veterinarian, petId).expectBody().jsonPath("$").isEmpty();
    }

    @Test
    void vaccine_billed_by_weight_tier_charges_the_price_for_the_weight_at_the_visit() {
        // given
        var vaccineBilledByWeight = createVaccineBilledByWeight();
        recordWeight(customerServiceStaff, visitId, 12.5);

        // when
        var response = requestVaccinate(veterinarian, visitId, vaccineBilledByWeight);

        // then
        response.expectStatus().isCreated();
        requestServicesPerformed(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$[0].price")
                .isEqualTo(300_000);
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void vaccinations_recorded_while_the_weight_is_corrected_take_the_price_of_the_new_weight() throws Exception {
        // given
        var vaccineBilledByWeight = createVaccineBilledByWeight();
        var version = recordWeight(customerServiceStaff, visitId, 4.35);
        var requests = new ArrayList<Callable<String>>();
        requests.add(() -> codeOf(requestRecordWeight(customerServiceStaff, visitId, 12.5, version)));
        Callable<String> vaccinating = () -> codeOf(requestVaccinate(veterinarian, visitId, vaccineBilledByWeight));
        requests.addAll(nCopies(4, vaccinating));

        // when
        var answers = atOnce(requests);

        // then
        assertThat(answers).containsOnly("accepted");
        requestServicesPerformed(customerServiceStaff, visitId)
                .expectBody()
                .jsonPath("$[*].price")
                .isEqualTo(List.of(300_000, 300_000, 300_000, 300_000));
    }

    @Test
    void vaccination_cannot_be_recorded_at_a_completed_visit() {
        // given
        recordWeight(customerServiceStaff, visitId, 12.5);
        completeVisit(customerServiceStaff, visitId);

        // when
        var response = requestVaccinate(veterinarian, visitId, vaccineId);

        // then
        expectRefused(response, 409, "visit-not-open");
    }

    @Test
    void vaccination_cannot_be_recorded_at_a_visit_of_another_clinic() {
        // given
        var veterinarianOfAnotherClinic = asNewStaffMember("VETERINARIAN");

        // when
        var response = requestVaccinate(veterinarianOfAnotherClinic, visitId, vaccineId);

        // then
        expectRefused(response, 404, "visit-not-found");
    }

    @Test
    void vaccine_must_be_given() {
        // given
        Map<String, Object> withoutVaccine = Map.of();

        // when
        var response = requestVaccinate(veterinarian, visitId, withoutVaccine);

        // then
        expectRefused(response, 400, "validation-failed");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "CUSTOMER_SERVICE_STAFF", "CUSTOMER"})
    void only_a_veterinarian_records_a_vaccination(String role) {
        // given
        var notVeterinarian = "CUSTOMER_SERVICE_STAFF".equals(role) ? customerServiceStaff : signedInAs(role);

        // when
        var response = requestVaccinate(notVeterinarian, visitId, vaccineId);

        // then
        expectForbidden(response);
        expectNoServicePerformed();
    }

    /** A Vaccine for dogs at 200,000 VND below 10 kg and 300,000 VND from 10 kg up. */
    private UUID createVaccineBilledByWeight() {
        var billedByWeight = createService(
                        admin,
                        weightTieredService(
                                createUniqueServiceCategory(),
                                uniqueServiceName(),
                                List.of(weightTier("0", "10", 200_000), weightTierFrom("10", 300_000))))
                .id();
        return createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21, billedByWeight))
                .id();
    }

    private void expectNoServicePerformed() {
        requestServicesPerformed(customerServiceStaff, visitId)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$")
                .isEmpty();
    }
}
