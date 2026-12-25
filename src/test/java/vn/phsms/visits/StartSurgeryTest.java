package vn.phsms.visits;

import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.goOnWithoutAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.recordAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestStartSurgery;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:01 in Vietnam on Monday 1 June 2026, with a walk-in Visit open since 09:00, assigned to a
 * colleague of the Veterinarian who operates.
 */
class StartSurgeryTest extends ApiTest {

    private UUID clinicId;
    private RestTestClient customerServiceStaff;
    private NewStaffMember assigned;
    private NewStaffMember surgeon;
    private RestTestClient veterinarian;
    private UUID petId;
    private UUID visitId;

    @BeforeEach
    void startWalkInVisit() {
        clinicId = createUniqueClinic();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        assigned = createStaffMember("VETERINARIAN", clinicId);
        surgeon = createStaffMember("VETERINARIAN", clinicId);
        veterinarian = signedIn(signIn(surgeon.username(), surgeon.password()));
        petId = addPetOfNewCustomer(customerServiceStaff);
        visitId = startVisit(customerServiceStaff, clinicId, petId, assigned.id());
        // Later than the Visit started, so a test tells the two times apart.
        clock.advance(Duration.ofMinutes(1));
    }

    @Test
    void veterinarian_starts_a_surgery_at_a_visit_assigned_to_a_colleague() throws Exception {
        // given
        recordAnesthesiaConsent(customerServiceStaff, visitId, "Nguyễn Thị Hoa");

        // when
        var response = requestStartSurgery(veterinarian, visitId);

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.id")
                .isNotEmpty()
                .jsonPath("$.visitId")
                .isEqualTo(visitId.toString())
                .jsonPath("$.surgeonId")
                .isEqualTo(surgeon.id().toString())
                .jsonPath("$.surgeonUsername")
                .isEqualTo(surgeon.username())
                .jsonPath("$.startedAt")
                .isEqualTo("2026-06-01T02:01:00Z")
                .jsonPath("$.finishedAt")
                .isEmpty()
                .jsonPath("$.version")
                .isEqualTo(0);
    }

    @Test
    void veterinarian_assigned_to_the_visit_starts_one_too() {
        // given
        var assignedVeterinarian = signedIn(signIn(assigned.username(), assigned.password()));
        goOnWithoutAnesthesiaConsent(assignedVeterinarian, visitId, "Bleeding heavily");

        // when
        var response = requestStartSurgery(assignedVeterinarian, visitId);

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.surgeonId")
                .isEqualTo(assigned.id().toString());
    }

    @Test
    void surgery_is_refused_until_a_veterinarian_decides_to_go_on_without_an_anesthesia_consent() {
        // when
        var before = requestStartSurgery(veterinarian, visitId);
        goOnWithoutAnesthesiaConsent(veterinarian, visitId, "Bleeding heavily");
        var after = requestStartSurgery(veterinarian, visitId);

        // then
        expectRefused(before, 409, "anesthesia-consent-missing");
        after.expectStatus().isCreated();
    }

    @Test
    void anesthesia_consent_of_another_visit_of_the_pet_does_not_count() throws Exception {
        // given
        recordAnesthesiaConsent(customerServiceStaff, visitId, "Nguyễn Thị Hoa");
        var anotherVisitId = startVisit(customerServiceStaff, clinicId, petId, assigned.id());

        // when
        var response = requestStartSurgery(veterinarian, anotherVisitId);

        // then
        expectRefused(response, 409, "anesthesia-consent-missing");
    }

    @Test
    void completed_visit_takes_no_surgery_whether_or_not_it_has_an_anesthesia_consent() throws Exception {
        // given
        var withoutConsent = visitId;
        var withConsent = startVisit(customerServiceStaff, clinicId, petId, assigned.id());
        recordAnesthesiaConsent(customerServiceStaff, withConsent, "Nguyễn Thị Hoa");
        for (var completed : new UUID[] {withoutConsent, withConsent}) {
            recordWeight(customerServiceStaff, completed, 4.35);
            completeVisit(customerServiceStaff, completed);
        }

        // when
        var refusedWithoutConsent = requestStartSurgery(veterinarian, withoutConsent);
        var refusedWithConsent = requestStartSurgery(veterinarian, withConsent);

        // then
        expectRefused(refusedWithoutConsent, 409, "visit-not-open");
        expectRefused(refusedWithConsent, 409, "visit-not-open");
    }

    @Test
    void visit_of_another_clinic_and_an_unknown_one_are_refused_with_visit_not_found() {
        // when
        var atAnotherClinic = requestStartSurgery(asNewStaffMember("VETERINARIAN"), visitId);
        var atUnknown = requestStartSurgery(veterinarian, UUID.randomUUID());

        // then
        expectRefused(atAnotherClinic, 404, "visit-not-found");
        expectRefused(atUnknown, 404, "visit-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "ADMIN", "CUSTOMER"})
    void only_veterinarians_start_a_surgery(String role) {
        // given
        goOnWithoutAnesthesiaConsent(veterinarian, visitId, "Bleeding heavily");
        var notAVeterinarian = role.equals("CUSTOMER_SERVICE_STAFF") ? customerServiceStaff : signedInAs(role);

        // when
        var response = requestStartSurgery(notAVeterinarian, visitId);

        // then
        expectForbidden(response);
    }
}
