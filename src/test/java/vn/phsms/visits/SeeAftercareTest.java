package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.finishSurgery;
import static vn.phsms.visits.VisitsApi.goOnWithoutAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestOwnPetVisits;
import static vn.phsms.visits.VisitsApi.startSurgery;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:00 in Vietnam on Monday 1 June 2026, with an open Visit of a Customer's own dog, where a
 * Veterinarian may operate.
 */
class SeeAftercareTest extends ApiTest {

    private RestTestClient customerServiceStaff;
    private RestTestClient veterinarian;
    private RestTestClient customer;
    private UUID petId;
    private UUID visitId;

    @BeforeEach
    void startVisitOfOwnPet() {
        var clinicId = createUniqueClinic();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var surgeon = createStaffMember("VETERINARIAN", clinicId);
        veterinarian = signedIn(signIn(surgeon.username(), surgeon.password()));
        customer = signedInAs("CUSTOMER");
        petId = addOwnPet(customer, dog("Vàng"));
        visitId = startVisit(customerServiceStaff, clinicId, petId, surgeon.id());
        recordWeight(customerServiceStaff, visitId, 12.5);
        goOnWithoutAnesthesiaConsent(veterinarian, visitId, "Bleeding heavily");
    }

    @Test
    void customer_sees_the_aftercare_of_each_surgery_once_the_visit_is_completed() {
        // given
        clock.advance(Duration.ofMinutes(1));
        var first = operate(Map.of("description", "Removed the spleen", "aftercare", "Keep the wound dry"));
        operate(Map.of("description", "Removed a cyst"));
        var third = operate(Map.of("description", "Removed a tooth", "aftercare", "Soft food for a week"));
        completeVisit(customerServiceStaff, visitId);

        // when
        var response = requestOwnPetVisits(customer, petId);

        // then
        expectRecords(response, visitId)
                .jsonPath("$[0].aftercare.length()")
                .isEqualTo(2)
                .jsonPath("$[0].aftercare[0].surgeryId")
                .isEqualTo(first.toString())
                .jsonPath("$[0].aftercare[0].surgeryStartedAt")
                .isEqualTo("2026-06-01T02:01:00Z")
                .jsonPath("$[0].aftercare[0].text")
                .isEqualTo("Keep the wound dry")
                .jsonPath("$[0].aftercare[1].surgeryId")
                .isEqualTo(third.toString())
                .jsonPath("$[0].aftercare[1].surgeryStartedAt")
                .isEqualTo("2026-06-01T02:05:00Z")
                .jsonPath("$[0].aftercare[1].text")
                .isEqualTo("Soft food for a week");
    }

    @Test
    void customer_sees_no_aftercare_while_the_visit_is_open() {
        // given
        operate(Map.of("description", "Removed the spleen", "aftercare", "Keep the wound dry"));

        // when
        var response = requestOwnPetVisits(customer, petId);

        // then
        response.expectStatus().isOk().expectBody().json("[]", JsonCompareMode.STRICT);
    }

    @Test
    void customer_never_sees_the_anesthetic_or_what_was_done() {
        // given
        operate(Map.of(
                "anesthetic", "Isoflurane 2%", "description", "Removed the spleen", "aftercare", "Keep the wound dry"));
        completeVisit(customerServiceStaff, visitId);

        // when
        var response = requestOwnPetVisits(customer, petId);

        // then
        var body = response.expectStatus().isOk().returnResult(String.class).getResponseBody();
        assertThat(body)
                .contains("Keep the wound dry")
                .doesNotContain("Isoflurane")
                .doesNotContain("spleen")
                .doesNotContain("anesthetic")
                .doesNotContain("description");
    }

    /** Starts a Surgery at the Visit and finishes it a minute later with these texts, a minute before the next one. */
    private UUID operate(Map<String, Object> texts) {
        var surgeryId = startSurgery(veterinarian, visitId);
        clock.advance(Duration.ofMinutes(1));
        finishSurgery(veterinarian, visitId, surgeryId, texts);
        clock.advance(Duration.ofMinutes(1));
        return surgeryId;
    }
}
