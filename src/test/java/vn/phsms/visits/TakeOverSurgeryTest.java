package vn.phsms.visits;

import static vn.phsms.staff.StaffApi.requestDeactivateStaffMember;
import static vn.phsms.staff.StaffApi.requestMoveStaffMember;
import static vn.phsms.visits.VisitsApi.finishSurgery;
import static vn.phsms.visits.VisitsApi.goOnWithoutAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.requestEditSurgery;
import static vn.phsms.visits.VisitsApi.requestFinishSurgery;
import static vn.phsms.visits.VisitsApi.startSurgery;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.surgeryTexts;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/**
 * Every test starts with a Surgery started at an open Visit, which a colleague takes over when its surgeon no longer
 * works at the Clinic.
 */
class TakeOverSurgeryTest extends ApiTest {

    private static final String DEACTIVATED = "deactivated";
    private static final String MOVED = "moved to another Clinic";

    private UUID clinicId;
    private NewStaffMember colleague;
    private RestTestClient signedInColleague;
    private NewStaffMember surgeon;
    private RestTestClient signedInSurgeon;
    private UUID visitId;
    private UUID surgeryId;

    @BeforeEach
    void startSurgeryAtWalkInVisit() {
        clinicId = createUniqueClinic();
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        colleague = createStaffMember("VETERINARIAN", clinicId);
        signedInColleague = signedIn(signIn(colleague.username(), colleague.password()));
        surgeon = createStaffMember("VETERINARIAN", clinicId);
        signedInSurgeon = signedIn(signIn(surgeon.username(), surgeon.password()));
        visitId = startVisit(customerServiceStaff, clinicId, addPetOfNewCustomer(customerServiceStaff), surgeon.id());
        goOnWithoutAnesthesiaConsent(signedInSurgeon, visitId, "Bleeding heavily");
        surgeryId = startSurgery(signedInSurgeon, visitId);
    }

    @ParameterizedTest
    @ValueSource(strings = {DEACTIVATED, MOVED})
    void another_veterinarian_of_the_clinic_finishes_the_surgery_of_a_surgeon_who_left(String departure) {
        // given
        leaveTheClinic(departure);

        // when
        var response = requestFinishSurgery(signedInColleague, visitId, surgeryId, surgeryTexts("Removed the spleen"));

        // then
        expectWrittenByColleague(response, "Removed the spleen");
    }

    @ParameterizedTest
    @ValueSource(strings = {DEACTIVATED, MOVED})
    void another_veterinarian_of_the_clinic_edits_the_surgery_of_a_surgeon_who_left(String departure) {
        // given
        finishSurgery(signedInSurgeon, visitId, surgeryId, surgeryTexts("Removed the spleen"));
        leaveTheClinic(departure);

        // when
        var response = requestEditSurgery(
                signedInColleague, visitId, surgeryId, surgeryTexts("Removed the spleen and a cyst"), 1);

        // then
        expectWrittenByColleague(response, "Removed the spleen and a cyst");
    }

    @Test
    void surgeon_who_moved_to_another_clinic_no_longer_reaches_the_surgery() {
        // given
        leaveTheClinic(MOVED);

        // when
        var response = requestFinishSurgery(signedInSurgeon, visitId, surgeryId, surgeryTexts("Removed the spleen"));

        // then
        expectRefused(response, 404, "visit-not-found");
    }

    @Test
    void only_the_surgeon_writes_the_surgery_again_after_moving_back_to_the_clinic() {
        // given
        leaveTheClinic(MOVED);
        requestMoveStaffMember(asFirstAdmin(), surgeon.id(), clinicId, surgeon.version() + 1)
                .expectStatus()
                .isOk();

        // when
        var byColleague =
                requestFinishSurgery(signedInColleague, visitId, surgeryId, surgeryTexts("Removed the spleen"));
        var bySurgeon = requestFinishSurgery(signedInSurgeon, visitId, surgeryId, surgeryTexts("Removed the spleen"));

        // then
        expectRefused(byColleague, 403, "not-surgeon");
        bySurgeon.expectStatus().isOk();
    }

    private void leaveTheClinic(String departure) {
        var admin = asFirstAdmin();
        var response = departure.equals(DEACTIVATED)
                ? requestDeactivateStaffMember(admin, surgeon.id())
                : requestMoveStaffMember(admin, surgeon.id(), createUniqueClinic(), surgeon.version());
        response.expectStatus().isOk();
    }

    /** The surgeon stays the one who operated. */
    private void expectWrittenByColleague(ResponseSpec response, String description) {
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.surgeonId")
                .isEqualTo(surgeon.id().toString())
                .jsonPath("$.surgeonUsername")
                .isEqualTo(surgeon.username())
                .jsonPath("$.description")
                .isEqualTo(description)
                .jsonPath("$.writtenBy")
                .isEqualTo(colleague.id().toString())
                .jsonPath("$.writtenByUsername")
                .isEqualTo(colleague.username());
    }
}
