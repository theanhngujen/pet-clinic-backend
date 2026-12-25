package vn.phsms.visits;

import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.createVaccine;
import static vn.phsms.catalog.CatalogApi.fixedPriceService;
import static vn.phsms.catalog.CatalogApi.requiringAnesthesia;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.catalog.CatalogApi.vaccine;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.scheduling.SchedulingApi.TUESDAY_MORNING;
import static vn.phsms.scheduling.SchedulingApi.bookAtFrontDesk;
import static vn.phsms.scheduling.SchedulingApi.checkIn;
import static vn.phsms.scheduling.SchedulingApi.createBookableClinic;
import static vn.phsms.visits.VisitsApi.anesthesiaConsentsAt;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.goOnWithoutAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.recordAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestAddService;
import static vn.phsms.visits.VisitsApi.requestGoOnWithoutAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.requestOpenVisits;
import static vn.phsms.visits.VisitsApi.requestOwnPetVisits;
import static vn.phsms.visits.VisitsApi.requestPetVisits;
import static vn.phsms.visits.VisitsApi.requestRecordWeight;
import static vn.phsms.visits.VisitsApi.requestStartVisit;
import static vn.phsms.visits.VisitsApi.requestVaccinate;
import static vn.phsms.visits.VisitsApi.requestVisitsOnDate;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:00 in Vietnam on Monday 1 June 2026, with an open walk-in Visit of a Customer's dog, assigned
 * to another Veterinarian than the one who decides, and dental cleaning, a Service that requires anesthesia.
 */
@ExtendWith(OutputCaptureExtension.class)
class GoOnWithoutAnesthesiaConsentTest extends ApiTest {

    private static final String REASON = "Bleeding heavily, the Customer cannot be reached";

    private RestTestClient admin;
    private UUID clinicId;
    private RestTestClient customerServiceStaff;
    private UUID assignedVeterinarianId;
    private NewStaffMember decider;
    private RestTestClient veterinarian;
    private RestTestClient customer;
    private UUID petId;
    private UUID visitId;
    private UUID dentalCleaning;

    @BeforeEach
    void startWalkInVisit() {
        admin = asFirstAdmin();
        clinicId = createUniqueClinic();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        assignedVeterinarianId = createStaffMember("VETERINARIAN", clinicId).id();
        decider = createStaffMember("VETERINARIAN", clinicId);
        veterinarian = signedIn(signIn(decider.username(), decider.password()));
        customer = signedInAs("CUSTOMER");
        petId = addOwnPet(customer, dog("Vàng"));
        visitId = startVisit(customerServiceStaff, clinicId, petId, assignedVeterinarianId);
        dentalCleaning = createService(
                        admin,
                        requiringAnesthesia(
                                fixedPriceService(createUniqueServiceCategory(), uniqueServiceName(), 900_000)))
                .id();
    }

    @Test
    void veterinarian_decides_that_a_visit_goes_on_without_an_anesthesia_consent() {
        // when
        var response = requestGoOnWithoutAnesthesiaConsent(veterinarian, visitId, "  " + REASON + " ");

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(visitId.toString())
                .jsonPath("$.withoutAnesthesiaConsent.decidedBy")
                .isEqualTo(decider.id().toString())
                .jsonPath("$.withoutAnesthesiaConsent.decidedByUsername")
                .isEqualTo(decider.username())
                .jsonPath("$.withoutAnesthesiaConsent.decidedAt")
                .isEqualTo("2026-06-01T02:00:00Z")
                .jsonPath("$.withoutAnesthesiaConsent.reason")
                .isEqualTo(REASON);
    }

    @Test
    void services_that_require_anesthesia_are_accepted_from_then_on() {
        // given
        var vaccineId = createVaccine(admin, vaccine(uniqueVaccineName(), "DOG", 21, dentalCleaning))
                .id();
        expectRefused(
                requestAddService(customerServiceStaff, visitId, dentalCleaning), 409, "anesthesia-consent-missing");

        // when
        goOnWithoutAnesthesiaConsent(veterinarian, visitId, REASON);

        // then
        requestAddService(customerServiceStaff, visitId, dentalCleaning)
                .expectStatus()
                .isCreated();
        requestAddService(veterinarian, visitId, dentalCleaning).expectStatus().isCreated();
        requestVaccinate(veterinarian, visitId, vaccineId).expectStatus().isCreated();
    }

    @Test
    void emergency_visit_and_the_visit_of_an_appointment_go_on_without_one_too() {
        // given
        var emergencyVisitId = requestStartVisit(customerServiceStaff, clinicId, petId, assignedVeterinarianId, true)
                .expectStatus()
                .isCreated()
                .returnResult(Identified.class)
                .getResponseBody()
                .id();
        var surgery = createUniqueServiceCategory();
        var bookableClinicId = createBookableClinic(admin, surgery, 1, TUESDAY_MORNING);
        var frontDesk = asNewStaffMember("CUSTOMER_SERVICE_STAFF", bookableClinicId);
        var surgeon = createStaffMember("VETERINARIAN", bookableClinicId);
        var visitOfAppointmentId = checkIn(
                frontDesk,
                bookAtFrontDesk(frontDesk, bookableClinicId, petId, surgery, "2026-06-02T08:00"),
                surgeon.id());

        // when
        goOnWithoutAnesthesiaConsent(veterinarian, emergencyVisitId, REASON);
        goOnWithoutAnesthesiaConsent(
                signedIn(signIn(surgeon.username(), surgeon.password())), visitOfAppointmentId, REASON);

        // then
        requestAddService(customerServiceStaff, emergencyVisitId, dentalCleaning)
                .expectStatus()
                .isCreated();
        requestAddService(frontDesk, visitOfAppointmentId, dentalCleaning)
                .expectStatus()
                .isCreated();
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN", "ADMIN"})
    void staff_and_admins_see_on_the_visit_who_decided_it_when_and_why_also_once_it_is_completed(String role) {
        // given
        goOnWithoutAnesthesiaConsent(veterinarian, visitId, REASON);
        clock.advance(Duration.ofMinutes(5));
        var reader = role.equals("ADMIN") ? admin : asNewStaffMember(role, clinicId);

        // when
        var open = requestOpenVisits(reader, clinicId);

        // then
        expectDecisionShown(open);

        // when
        requestRecordWeight(customerServiceStaff, visitId, 4.35, 1)
                .expectStatus()
                .isOk();
        completeVisit(customerServiceStaff, visitId);
        var ofTheDay = requestVisitsOnDate(reader, clinicId, "2026-06-01");
        var history = requestPetVisits(reader, petId);
        var historyAtAnotherClinic = requestPetVisits(signedInAs(role), petId);

        // then
        expectDecisionShown(ofTheDay);
        expectDecisionShown(history);
        expectDecisionShown(historyAtAnotherClinic);
    }

    @Test
    void decision_is_never_shown_as_an_anesthesia_consent() {
        // when
        goOnWithoutAnesthesiaConsent(veterinarian, visitId, REASON);

        // then
        assertThat(anesthesiaConsentsAt(customerServiceStaff, visitId)).isEmpty();
    }

    @Test
    void visit_without_the_decision_shows_none() throws Exception {
        // given
        recordAnesthesiaConsent(customerServiceStaff, visitId, "Nguyễn Thị Hoa");

        // when
        var response = requestPetVisits(customerServiceStaff, petId);

        // then
        expectRecords(response, visitId)
                .jsonPath("$[0].withoutAnesthesiaConsent")
                .isEmpty();
    }

    @Test
    void customer_does_not_see_the_decision() {
        // given
        goOnWithoutAnesthesiaConsent(veterinarian, visitId, REASON);
        requestRecordWeight(customerServiceStaff, visitId, 4.35, 1)
                .expectStatus()
                .isOk();
        completeVisit(customerServiceStaff, visitId);

        // when
        var response = requestOwnPetVisits(customer, petId);

        // then
        var body = response.expectStatus().isOk().returnResult(String.class).getResponseBody();
        assertThat(body).contains(visitId.toString()).doesNotContain(REASON).doesNotContain("nesthesia");
    }

    @Test
    void anesthesia_consent_can_still_be_recorded_after_the_decision_which_stays_on_the_visit() throws Exception {
        // given
        goOnWithoutAnesthesiaConsent(veterinarian, visitId, REASON);

        // when
        recordAnesthesiaConsent(customerServiceStaff, visitId, "Nguyễn Thị Hoa");

        // then
        assertThat(anesthesiaConsentsAt(customerServiceStaff, visitId)).hasSize(1);
        expectDecisionShown(requestPetVisits(customerServiceStaff, petId));
        requestAddService(customerServiceStaff, visitId, dentalCleaning)
                .expectStatus()
                .isCreated();
    }

    @Test
    void visit_with_an_anesthesia_consent_in_force_does_not_go_on_without_one() throws Exception {
        // given
        recordAnesthesiaConsent(customerServiceStaff, visitId, "Nguyễn Thị Hoa");

        // when
        var response = requestGoOnWithoutAnesthesiaConsent(veterinarian, visitId, REASON);

        // then
        expectRefused(response, 409, "anesthesia-consent-in-force");
    }

    @Test
    void decision_is_made_once_and_keeps_its_first_reason() {
        // given
        goOnWithoutAnesthesiaConsent(veterinarian, visitId, REASON);

        // when
        var response = requestGoOnWithoutAnesthesiaConsent(
                asNewStaffMember("VETERINARIAN", clinicId), visitId, "Another reason");

        // then
        expectRefused(response, 409, "already-going-on-without-anesthesia-consent");
        expectDecisionShown(requestPetVisits(customerServiceStaff, petId));
    }

    @Test
    void decision_without_a_reason_is_refused() {
        // when
        var leftOut = requestGoOnWithoutAnesthesiaConsent(veterinarian, visitId, Map.of());
        var blank = requestGoOnWithoutAnesthesiaConsent(veterinarian, visitId, " ");
        var tooLong = requestGoOnWithoutAnesthesiaConsent(veterinarian, visitId, "a".repeat(501));

        // then
        for (var response : new ResponseSpec[] {leftOut, blank, tooLong}) {
            response.expectStatus()
                    .isBadRequest()
                    .expectBody()
                    .jsonPath("$.code")
                    .isEqualTo("validation-failed")
                    .jsonPath("$.errors[0].field")
                    .isEqualTo("reason");
        }
        expectRefused(
                requestAddService(customerServiceStaff, visitId, dentalCleaning), 409, "anesthesia-consent-missing");
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "ADMIN", "CUSTOMER"})
    void only_veterinarians_decide_it(String role) {
        // given
        var notAVeterinarian = role.equals("CUSTOMER_SERVICE_STAFF") ? customerServiceStaff : signedInAs(role);

        // when
        var response = requestGoOnWithoutAnesthesiaConsent(notAVeterinarian, visitId, REASON);

        // then
        expectForbidden(response);
    }

    @Test
    void visit_of_another_clinic_and_an_unknown_one_are_refused_with_visit_not_found() {
        // when
        var atAnotherClinic = requestGoOnWithoutAnesthesiaConsent(asNewStaffMember("VETERINARIAN"), visitId, REASON);
        var atUnknown = requestGoOnWithoutAnesthesiaConsent(veterinarian, UUID.randomUUID(), REASON);

        // then
        expectRefused(atAnotherClinic, 404, "visit-not-found");
        expectRefused(atUnknown, 404, "visit-not-found");
    }

    @Test
    void completed_visit_no_longer_goes_on_without_one() {
        // given
        recordWeight(customerServiceStaff, visitId, 4.35);
        completeVisit(customerServiceStaff, visitId);

        // when
        var response = requestGoOnWithoutAnesthesiaConsent(veterinarian, visitId, REASON);

        // then
        expectRefused(response, 409, "visit-not-open");
    }

    @Test
    void reason_is_never_logged(CapturedOutput output) {
        // given
        var reason = "Reason " + UUID.randomUUID();

        // when
        goOnWithoutAnesthesiaConsent(veterinarian, visitId, reason);

        // then
        assertThat(output.getAll())
                .contains("Visit " + visitId + " goes on without an Anesthesia Consent")
                .doesNotContain(reason);
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void only_the_first_of_several_decisions_made_at_once_counts() throws Exception {
        // given
        Callable<String> deciding = () -> codeOf(requestGoOnWithoutAnesthesiaConsent(veterinarian, visitId, REASON));

        // when
        var answers = atOnce(nCopies(4, deciding));

        // then
        assertThat(answers)
                .containsExactlyInAnyOrderElementsOf(List.of(
                        "accepted",
                        "already-going-on-without-anesthesia-consent",
                        "already-going-on-without-anesthesia-consent",
                        "already-going-on-without-anesthesia-consent"));
    }

    private void expectDecisionShown(ResponseSpec visits) {
        expectRecords(visits, visitId)
                .jsonPath("$[0].withoutAnesthesiaConsent.decidedBy")
                .isEqualTo(decider.id().toString())
                .jsonPath("$[0].withoutAnesthesiaConsent.decidedByUsername")
                .isEqualTo(decider.username())
                .jsonPath("$[0].withoutAnesthesiaConsent.decidedAt")
                .isEqualTo("2026-06-01T02:00:00Z")
                .jsonPath("$[0].withoutAnesthesiaConsent.reason")
                .isEqualTo(REASON);
    }

    /** The error code of a refused request, or {@code accepted}. */
    private static String codeOf(ResponseSpec response) {
        var code = response.returnResult(Refusal.class).getResponseBody().code();
        return code == null ? "accepted" : code;
    }

    /** The id of a Visit. */
    private record Identified(UUID id) {}

    /** The error code of a problem-details response; null when the request was accepted. */
    private record Refusal(String code) {}
}
