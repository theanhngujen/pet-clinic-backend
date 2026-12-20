package vn.phsms.visits;

import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestCompleteVisit;
import static vn.phsms.visits.VisitsApi.requestOpenVisits;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026, with an open walk-in Visit without a weight. */
class CompleteVisitTest extends ApiTest {

    private UUID clinicId;
    private RestTestClient staffMember;
    private UUID visitId;

    @BeforeEach
    void startWalkInVisit() {
        clinicId = createUniqueClinic();
        staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var petId = addPetOfCustomer(
                staffMember, createCustomer(staffMember, "Nguyễn Thị Hoa", uniquePhoneNumber()), dog("Vàng"));
        visitId = startVisit(
                staffMember,
                clinicId,
                petId,
                createStaffMember("VETERINARIAN", clinicId).id());
    }

    @Test
    void completed_visit_leaves_the_open_visits_of_the_clinic() {
        // given
        recordWeight(staffMember, visitId, 4.35);
        clock.advance(Duration.ofMinutes(10));

        // when
        var response = requestCompleteVisit(staffMember, visitId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo("COMPLETED")
                .jsonPath("$.weightKg")
                .isEqualTo(4.35)
                .jsonPath("$.completedAt")
                .isEqualTo("2026-06-01T02:10:00Z");
        requestOpenVisits(staffMember, clinicId).expectBody().json("[]", JsonCompareMode.STRICT);
    }

    @Test
    void visit_without_a_recorded_weight_cannot_be_completed() {
        // given
        var withoutWeight = visitId;

        // when
        var response = requestCompleteVisit(staffMember, withoutWeight);

        // then
        expectRefused(response, 409, "weight-not-recorded");
        requestOpenVisits(staffMember, clinicId)
                .expectBody()
                .jsonPath("$[0].id")
                .isEqualTo(visitId.toString());
    }

    @Test
    void completed_visit_cannot_be_completed_again() {
        // given
        recordWeight(staffMember, visitId, 4.35);
        completeVisit(staffMember, visitId);

        // when
        var response = requestCompleteVisit(staffMember, visitId);

        // then
        expectRefused(response, 409, "visit-not-open");
    }

    @Test
    void staff_cannot_complete_a_visit_of_another_clinic() {
        // given
        recordWeight(staffMember, visitId, 4.35);
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF");

        // when
        var response = requestCompleteVisit(staffOfAnotherClinic, visitId);
        var unknown = requestCompleteVisit(staffMember, UUID.randomUUID());

        // then
        expectRefused(response, 404, "visit-not-found");
        expectRefused(unknown, 404, "visit-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER"})
    void only_customer_service_staff_complete_a_visit(String role) {
        // given
        var notCustomerServiceStaff = signedInAs(role);

        // when
        var response = requestCompleteVisit(notCustomerServiceStaff, visitId);

        // then
        expectForbidden(response);
    }
}
