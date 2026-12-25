package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.finishSurgery;
import static vn.phsms.visits.VisitsApi.goOnWithoutAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.requestAddAddendum;
import static vn.phsms.visits.VisitsApi.requestCompleteVisit;
import static vn.phsms.visits.VisitsApi.requestEditSurgery;
import static vn.phsms.visits.VisitsApi.requestFinishSurgery;
import static vn.phsms.visits.VisitsApi.requestRecordWeight;
import static vn.phsms.visits.VisitsApi.requestStartSurgery;
import static vn.phsms.visits.VisitsApi.startSurgery;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.surgeryTexts;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with an open Visit that goes on without an Anesthesia Consent and has no Surgery yet. */
class CompleteVisitWithSurgeriesTest extends ApiTest {

    private UUID clinicId;
    private NewStaffMember staffMember;
    private RestTestClient customerServiceStaff;
    private NewStaffMember surgeon;
    private RestTestClient veterinarian;
    private UUID petId;
    private UUID visitId;

    @BeforeEach
    void startWalkInVisit() {
        clinicId = createUniqueClinic();
        staffMember = createStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        customerServiceStaff = signedIn(signIn(staffMember.username(), staffMember.password()));
        surgeon = createStaffMember("VETERINARIAN", clinicId);
        veterinarian = signedIn(signIn(surgeon.username(), surgeon.password()));
        petId = addPetOfNewCustomer(customerServiceStaff);
        visitId = startVisitReadyForSurgery();
    }

    @Test
    void visit_is_completed_only_once_each_of_its_surgeries_is_finished() {
        // given
        recordWeightAt(visitId);
        var first = startSurgery(veterinarian, visitId);
        var second = startSurgery(veterinarian, visitId);

        // when
        var withTwoUnfinished = requestCompleteVisit(customerServiceStaff, visitId);
        finishSurgery(veterinarian, visitId, second, surgeryTexts("Removed a tooth"));
        var withOneUnfinished = requestCompleteVisit(customerServiceStaff, visitId);
        finishSurgery(veterinarian, visitId, first, surgeryTexts("Removed the spleen"));
        var withNoneUnfinished = requestCompleteVisit(customerServiceStaff, visitId);

        // then
        expectRefused(withTwoUnfinished, 409, "surgery-not-finished");
        expectRefused(withOneUnfinished, 409, "surgery-not-finished");
        withNoneUnfinished
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo("COMPLETED");
    }

    @Test
    void missing_weight_is_refused_before_an_unfinished_surgery() {
        // given
        startSurgery(veterinarian, visitId);

        // when
        var response = requestCompleteVisit(customerServiceStaff, visitId);

        // then
        expectRefused(response, 409, "weight-not-recorded");
    }

    @Test
    void unfinished_surgery_of_another_visit_of_the_pet_does_not_count() {
        // given
        startSurgery(veterinarian, startVisitReadyForSurgery());
        recordWeightAt(visitId);

        // when
        var response = requestCompleteVisit(customerServiceStaff, visitId);

        // then
        response.expectStatus().isOk();
    }

    @Test
    void visit_kept_open_overnight_for_a_surgery_is_completed_the_next_day() {
        // given
        recordWeightAt(visitId);
        var surgeryId = startSurgery(veterinarian, visitId);
        clock.advance(Duration.ofDays(1));
        finishSurgery(
                signedIn(signIn(surgeon.username(), surgeon.password())),
                visitId,
                surgeryId,
                surgeryTexts("Removed the spleen"));
        clock.advance(Duration.ofMinutes(5));

        // when
        var response = requestCompleteVisit(signedIn(signIn(staffMember.username(), staffMember.password())), visitId);

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.completedAt").isEqualTo("2026-06-02T02:05:00Z");
    }

    @Test
    void completed_visit_takes_no_change_of_its_surgeries_but_still_an_addendum() {
        // given
        recordWeightAt(visitId);
        var surgeryId = startSurgery(veterinarian, visitId);
        finishSurgery(veterinarian, visitId, surgeryId, surgeryTexts("Removed the spleen"));
        completeVisit(customerServiceStaff, visitId);

        // when
        var start = requestStartSurgery(veterinarian, visitId);
        var finish = requestFinishSurgery(veterinarian, visitId, surgeryId, surgeryTexts("Removed a tooth"));
        var edit = requestEditSurgery(veterinarian, visitId, surgeryId, surgeryTexts("Removed a tooth"), 1);
        var editByAColleague = requestEditSurgery(
                asNewStaffMember("VETERINARIAN", clinicId), visitId, surgeryId, surgeryTexts("Removed a tooth"), 1);
        var addendum = requestAddAddendum(veterinarian, visitId, Map.of("text", "A cyst was removed too"));

        // then
        expectRefused(start, 409, "visit-not-open");
        expectRefused(finish, 409, "visit-not-open");
        expectRefused(edit, 409, "visit-not-open");
        expectRefused(editByAColleague, 409, "visit-not-open");
        addendum.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.medicalRecord.addenda[0].text")
                .isEqualTo("A cyst was removed too");
    }

    /** With one Visit alone, the start would rarely fall between the completion reading its Surgeries and saving it. */
    @RepeatedTest(value = 5, failureThreshold = 1)
    void surgery_started_while_the_visit_is_completed_succeeds_or_the_completion_does() throws Exception {
        // given
        var visitIds = Stream.generate(this::startVisitReadyForSurgery).limit(8).toList();
        var requests = new ArrayList<Callable<String>>();
        for (var racedVisitId : visitIds) {
            recordWeightAt(racedVisitId);
            requests.add(() -> codeOf(requestStartSurgery(veterinarian, racedVisitId)));
            requests.add(() -> codeOf(requestCompleteVisit(customerServiceStaff, racedVisitId)));
        }

        // when
        var answers = atOnce(requests);

        // then
        for (var visit = 0; visit < visitIds.size(); visit++) {
            assertThat(answers.subList(2 * visit, 2 * visit + 2))
                    .as("start and completion")
                    .isIn(List.of("accepted", "surgery-not-finished"), List.of("visit-not-open", "accepted"));
        }
    }

    /** The decision to go on without an Anesthesia Consent already changed the Visit once. */
    private void recordWeightAt(UUID decidedVisitId) {
        requestRecordWeight(customerServiceStaff, decidedVisitId, 4.35, 1)
                .expectStatus()
                .isOk();
    }

    private UUID startVisitReadyForSurgery() {
        var startedVisitId = startVisit(customerServiceStaff, clinicId, petId, surgeon.id());
        goOnWithoutAnesthesiaConsent(veterinarian, startedVisitId, "Bleeding heavily");
        return startedVisitId;
    }
}
