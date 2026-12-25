package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.visits.VisitsApi.issueHealthCertificate;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestOwnPetHealthCertificates;
import static vn.phsms.visits.VisitsApi.requestPetHealthCertificates;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;

class ReadHealthCertificatesTest extends WithVisitForHealthCertificate {

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF", "ADMIN"})
    void staff_of_every_clinic_and_admins_read_the_health_certificates_of_a_pet_from_every_clinic_latest_first(
            String role) {
        // given
        var first = issuedJson(veterinarian, visitId);
        clock.advance(Duration.ofMinutes(1));
        var second = issuedAtAnotherClinic();
        var staffOfNeitherClinic = signedInAs(role);

        // when
        var response = requestPetHealthCertificates(staffOfNeitherClinic, petId);

        // then
        response.expectStatus().isOk().expectBody().json("[" + second + "," + first + "]", JsonCompareMode.STRICT);
    }

    @Test
    void customer_reads_a_health_certificate_of_their_pet_as_soon_as_it_is_issued() {
        // given
        issueHealthCertificate(veterinarian, visitId, "2026-06-11");
        var customer = signedIn(signInCustomer(customerPhoneNumber));

        // when
        var response = requestOwnPetHealthCertificates(customer, petId);

        // then
        assertThat(recordsWithout(Set.of(), response))
                .hasSize(1)
                .isEqualTo(recordsWithout(FIELDS_FOR_STAFF, requestPetHealthCertificates(veterinarian, petId)));
    }

    @Test
    void health_certificates_of_another_pet_are_left_out() {
        // given
        issueHealthCertificate(veterinarian, visitId, "2026-06-11");
        var anotherPetId = addPetOfNewCustomer(customerServiceStaff);

        // when
        var response = requestPetHealthCertificates(customerServiceStaff, anotherPetId);

        // then
        expectRecords(response);
    }

    @Test
    void customer_cannot_read_health_certificates_of_another_customers_pet() {
        // given
        issueHealthCertificate(veterinarian, visitId, "2026-06-11");
        var anotherCustomer = signedInAs("CUSTOMER");

        // when
        var response = requestOwnPetHealthCertificates(anotherCustomer, petId);

        // then
        expectRefused(response, 404, "pet-not-found");
    }

    @Test
    void health_certificates_of_an_unknown_pet_are_refused_with_pet_not_found() {
        // when
        var response = requestPetHealthCertificates(customerServiceStaff, UUID.randomUUID());

        // then
        expectRefused(response, 404, "pet-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"mark-deceased", "mark-no-longer-owned"})
    void health_certificates_of_a_pet_that_is_no_longer_active_stay_readable(String stateChange) {
        // given
        var issued = issueHealthCertificate(veterinarian, visitId, "2026-06-11");
        requestMarkPet(customerServiceStaff, petId, stateChange).expectStatus().isOk();

        // when
        var asCustomer = requestOwnPetHealthCertificates(signedIn(signInCustomer(customerPhoneNumber)), petId);
        var asStaff = requestPetHealthCertificates(customerServiceStaff, petId);

        // then
        expectRecords(asCustomer, issued.id());
        expectRecords(asStaff, issued.id());
    }

    @Test
    void customers_and_staff_read_health_certificates_only_through_their_own_endpoint() {
        // given
        var customer = signedIn(signInCustomer(customerPhoneNumber));

        // when
        var asStaff = requestPetHealthCertificates(customer, petId);
        var asCustomer = requestOwnPetHealthCertificates(veterinarian, petId);

        // then
        expectForbidden(asStaff);
        expectForbidden(asCustomer);
    }

    /** Issues a Health Certificate at a new Visit of the Pet at a new Clinic and returns it as the API answers it. */
    private String issuedAtAnotherClinic() {
        var colleague = createStaffMember("VETERINARIAN");
        var staffMember = asNewStaffMember("CUSTOMER_SERVICE_STAFF", colleague.clinicId());
        var visitAtAnotherClinic = startVisit(staffMember, colleague.clinicId(), petId, colleague.id());
        recordWeight(staffMember, visitAtAnotherClinic, 12.7);
        return issuedJson(signedIn(signIn(colleague.username(), colleague.password())), visitAtAnotherClinic);
    }
}
