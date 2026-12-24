package vn.phsms.visits;

import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.billing.BillingApi.awaitInvoiceOfVisit;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createVaccine;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.catalog.CatalogApi.vaccine;
import static vn.phsms.catalog.CatalogApi.weightTier;
import static vn.phsms.catalog.CatalogApi.weightTierFrom;
import static vn.phsms.catalog.CatalogApi.weightTieredService;
import static vn.phsms.visits.VisitsApi.addService;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.removeService;
import static vn.phsms.visits.VisitsApi.requestCompleteVisit;
import static vn.phsms.visits.VisitsApi.requestOverridePrice;
import static vn.phsms.visits.VisitsApi.requestRecordWeight;
import static vn.phsms.visits.VisitsApi.requestRemoveService;
import static vn.phsms.visits.VisitsApi.requestServicesPerformed;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.vaccinate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;
import vn.phsms.visits.VisitsApi.ServicePerformed;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026, with an open walk-in Visit without Services. */
class RemoveServicePerformedTest extends ApiTest {

    private RestTestClient admin;
    private UUID clinicId;
    private RestTestClient customerServiceStaff;
    private UUID visitId;
    private UUID examination;

    @BeforeEach
    void startWalkInVisit() {
        admin = asFirstAdmin();
        clinicId = createUniqueClinic();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        visitId = startWalkInVisitOfNewPet();
        examination = createService(
                        admin, fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 150_000))
                .id();
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void staff_remove_a_service_from_an_open_visit_which_records_who_removed_it_and_when(String role) {
        // given
        var removed = addService(customerServiceStaff, visitId, examination);
        clock.advance(Duration.ofMinutes(1));
        var kept = addService(customerServiceStaff, visitId, examination);
        clock.advance(Duration.ofMinutes(1));
        var remover = createStaffMember(role, clinicId);

        // when
        var response =
                requestRemoveService(signedIn(signIn(remover.username(), remover.password())), visitId, removed.id());

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(removed.id().toString())
                .jsonPath("$.removedBy")
                .isEqualTo(remover.id().toString())
                .jsonPath("$.removedAt")
                .isEqualTo("2026-06-01T02:02:00Z");
        expectRecords(requestServicesPerformed(customerServiceStaff, visitId), kept.id());
    }

    @Test
    void service_that_was_removed_can_be_neither_removed_again_nor_priced() {
        // given
        var removed = addService(customerServiceStaff, visitId, examination);
        removeService(customerServiceStaff, visitId, removed.id());

        // when
        var removal = requestRemoveService(customerServiceStaff, visitId, removed.id());
        var override = requestOverridePrice(
                asNewStaffMember("VETERINARIAN", clinicId),
                visitId,
                removed.id(),
                Map.of("price", 90_000, "reason", "Regular Customer", "version", 1));

        // then
        expectRefused(removal, 404, "service-performed-not-found");
        expectRefused(override, 404, "service-performed-not-found");
    }

    @Test
    void service_cannot_be_removed_from_a_completed_visit() {
        // given
        var performed = addService(customerServiceStaff, visitId, examination);
        recordWeight(customerServiceStaff, visitId, 4.35);
        completeVisit(customerServiceStaff, visitId);

        // when
        var response = requestRemoveService(customerServiceStaff, visitId, performed.id());

        // then
        expectRefused(response, 409, "visit-not-open");
        expectRecords(requestServicesPerformed(customerServiceStaff, visitId), performed.id());
    }

    @Test
    void service_cannot_be_removed_from_a_visit_of_another_clinic_or_one_it_is_not_at() {
        // given
        var performed = addService(customerServiceStaff, visitId, examination);
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        var anotherVisitId = startWalkInVisitOfNewPet();

        // when
        var anotherClinic = requestRemoveService(staffOfAnotherClinic, visitId, performed.id());
        var unknownVisit = requestRemoveService(customerServiceStaff, UUID.randomUUID(), performed.id());
        var anotherVisit = requestRemoveService(customerServiceStaff, anotherVisitId, performed.id());
        var unknownService = requestRemoveService(customerServiceStaff, visitId, UUID.randomUUID());

        // then
        expectRefused(anotherClinic, 404, "visit-not-found");
        expectRefused(unknownVisit, 404, "visit-not-found");
        expectRefused(anotherVisit, 404, "service-performed-not-found");
        expectRefused(unknownService, 404, "service-performed-not-found");
        expectRecords(requestServicesPerformed(customerServiceStaff, visitId), performed.id());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "CUSTOMER"})
    void only_staff_of_a_clinic_remove_a_service(String role) {
        // given
        var performed = addService(customerServiceStaff, visitId, examination);
        var notStaffOfAClinic = signedInAs(role);

        // when
        var response = requestRemoveService(notStaffOfAClinic, visitId, performed.id());

        // then
        expectForbidden(response);
        expectRecords(requestServicesPerformed(customerServiceStaff, visitId), performed.id());
    }

    @Test
    void correcting_the_weight_neither_brings_a_removed_service_back_nor_prices_it_again() {
        // given
        var grooming = createService(
                        admin,
                        weightTieredService(
                                createUniqueServiceCategory(),
                                uniqueServiceName(),
                                List.of(weightTier("0", "5", 100_000), weightTierFrom("5", 150_000))))
                .id();
        var version = recordWeight(customerServiceStaff, visitId, 4.35);
        var removed = addService(customerServiceStaff, visitId, grooming);
        clock.advance(Duration.ofMinutes(1));
        var kept = addService(customerServiceStaff, visitId, grooming);
        removeService(customerServiceStaff, visitId, removed.id());

        // when
        var response = requestRecordWeight(customerServiceStaff, visitId, 12.5, version);

        // then
        response.expectStatus().isOk();
        expectRecords(requestServicesPerformed(customerServiceStaff, visitId), kept.id())
                .jsonPath("$[0].price")
                .isEqualTo(150_000);
    }

    @Test
    void service_a_vaccination_added_stays_while_the_same_service_added_by_hand_is_removed() {
        // given
        var vaccineId = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21, examination))
                .id();
        vaccinate(asNewStaffMember("VETERINARIAN", clinicId), visitId, vaccineId);
        clock.advance(Duration.ofMinutes(1));
        var byHand = addService(customerServiceStaff, visitId, examination);
        var ofVaccination = servicesPerformed().getFirst();

        // when
        var removalOfVaccination = requestRemoveService(customerServiceStaff, visitId, ofVaccination.id());
        var removalByHand = requestRemoveService(customerServiceStaff, visitId, byHand.id());

        // then
        expectRefused(removalOfVaccination, 409, "service-not-added-by-hand");
        removalByHand.expectStatus().isOk();
        expectRecords(requestServicesPerformed(customerServiceStaff, visitId), ofVaccination.id());
    }

    @Test
    void staff_see_which_services_of_a_visit_were_added_by_hand() {
        // given
        var vaccineId = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21, examination))
                .id();
        vaccinate(asNewStaffMember("VETERINARIAN", clinicId), visitId, vaccineId);
        clock.advance(Duration.ofMinutes(1));
        addService(customerServiceStaff, visitId, examination);

        // when
        var response = requestServicesPerformed(customerServiceStaff, visitId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].addedByHand")
                .isEqualTo(false)
                .jsonPath("$[1].addedByHand")
                .isEqualTo(true);
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void only_the_first_of_several_staff_members_removes_a_service() throws Exception {
        // given
        var performed = addService(customerServiceStaff, visitId, examination);
        Callable<String> removing = () -> statusOf(requestRemoveService(customerServiceStaff, visitId, performed.id()));

        // when
        var answers = atOnce(Collections.nCopies(4, removing));

        // then
        assertThat(answers).containsExactlyInAnyOrder("200 OK", "404 NOT_FOUND", "404 NOT_FOUND", "404 NOT_FOUND");
    }

    /** A removal that comes after the completion is refused, so the Invoice charges exactly what the Visit shows. */
    @RepeatedTest(value = 5, failureThreshold = 1)
    void services_removed_while_the_visit_is_completed_are_off_its_invoice_or_stay_at_the_visit() throws Exception {
        // given
        recordWeight(customerServiceStaff, visitId, 4.35);
        var requests = new ArrayList<Callable<String>>();
        requests.add(() -> statusOf(requestCompleteVisit(customerServiceStaff, visitId)));
        // Each remover sends one removal after another, so some are under way whenever the completion commits.
        for (var remover = 0; remover < 8; remover++) {
            var performed = Stream.generate(() -> addService(customerServiceStaff, visitId, examination))
                    .limit(4)
                    .toList();
            requests.add(() -> performed.stream()
                    .map(service -> statusOf(requestRemoveService(customerServiceStaff, visitId, service.id())))
                    .distinct()
                    .collect(joining(", ")));
        }

        // when
        var answers = atOnce(requests);

        // then
        assertThat(answers.getFirst()).isEqualTo("200 OK");
        assertThat(answers.subList(1, answers.size())).isSubsetOf("200 OK", "200 OK, 409 CONFLICT", "409 CONFLICT");
        assertThat(awaitInvoiceOfVisit(customerServiceStaff, visitId).lines()).hasSameSizeAs(servicesPerformed());
    }

    private List<ServicePerformed> servicesPerformed() {
        return requestServicesPerformed(customerServiceStaff, visitId)
                .expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<ServicePerformed>>() {})
                .getResponseBody();
    }

    private UUID startWalkInVisitOfNewPet() {
        return startVisit(
                customerServiceStaff,
                clinicId,
                addPetOfNewCustomer(customerServiceStaff),
                createStaffMember("VETERINARIAN", clinicId).id());
    }
}
