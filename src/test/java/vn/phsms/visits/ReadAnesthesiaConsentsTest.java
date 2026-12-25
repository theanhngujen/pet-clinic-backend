package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.support.StoredPhotos.photoOf;
import static vn.phsms.support.StoredPhotos.readFromStorage;
import static vn.phsms.visits.VisitsApi.anesthesiaConsent;
import static vn.phsms.visits.VisitsApi.anesthesiaConsentsAt;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestAnesthesiaConsents;
import static vn.phsms.visits.VisitsApi.requestRecordAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with an open walk-in Visit of a Customer who signed an Anesthesia Consent. */
@ExtendWith(OutputCaptureExtension.class)
class ReadAnesthesiaConsentsTest extends ApiTest {

    private static final String SIGNER_NAME = "Nguyễn Thị Hoa";

    private RestTestClient customer;
    private UUID clinicId;
    private RestTestClient customerServiceStaff;
    private UUID visitId;

    @BeforeEach
    void customerSignsAnAnesthesiaConsent() throws Exception {
        customer = signedInAs("CUSTOMER");
        clinicId = createUniqueClinic();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        visitId = startVisit(
                customerServiceStaff,
                clinicId,
                addOwnPet(customer, dog("Vàng")),
                createStaffMember("VETERINARIAN", clinicId).id());
        recordAnesthesiaConsent(customerServiceStaff, visitId, SIGNER_NAME);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN", "ADMIN"})
    void staff_of_any_clinic_and_admins_read_it_with_a_short_lived_url_of_its_photo(String role) throws Exception {
        // given
        recordWeight(customerServiceStaff, visitId, 4.35);
        completeVisit(customerServiceStaff, visitId);
        var notOfTheClinic = signedInAs(role);

        // when
        var consents = anesthesiaConsentsAt(notOfTheClinic, visitId);

        // then
        assertThat(consents).hasSize(1);
        assertThat(consents.getFirst().signerName()).isEqualTo(SIGNER_NAME);
        var photoUrl = consents.getFirst().photoUrl();
        assertThat(photoUrl).hasParameter("X-Amz-Expires", "900");
        assertThat(readFromStorage(photoUrl).body()).isEqualTo(photoOf("the paper signed by " + SIGNER_NAME));
    }

    @Test
    void customer_cannot_read_even_the_one_they_signed() {
        // when
        var response = requestAnesthesiaConsents(customer, visitId);

        // then
        expectForbidden(response);
    }

    @Test
    void visit_without_one_has_none_and_an_unknown_visit_is_not_found() {
        // given
        var withoutOne = startWalkInVisitOfNewPet(customerServiceStaff, clinicId);

        // when
        var none = requestAnesthesiaConsents(customerServiceStaff, withoutOne);
        var unknown = requestAnesthesiaConsents(customerServiceStaff, UUID.randomUUID());

        // then
        none.expectStatus().isOk().expectBody().json("[]", JsonCompareMode.STRICT);
        expectRefused(unknown, 404, "visit-not-found");
    }

    @Test
    void name_of_the_signer_is_never_logged(CapturedOutput output) throws Exception {
        // given
        var signerName = "Signer " + UUID.randomUUID();

        // when
        recordAnesthesiaConsent(customerServiceStaff, visitId, signerName);
        var withoutPhoto = requestRecordAnesthesiaConsent(
                customerServiceStaff, visitId, anesthesiaConsent(signerName, "2026-06-01T08:45", UUID.randomUUID()));
        var malformed = requestRecordAnesthesiaConsent(
                customerServiceStaff, visitId, anesthesiaConsent(signerName, "2026-06-01T08:45Z", UUID.randomUUID()));
        var consents = anesthesiaConsentsAt(customerServiceStaff, visitId);

        // then
        expectRefused(withoutPhoto, 409, "photo-not-uploaded");
        expectRefused(malformed, 400, "malformed-request");
        assertThat(consents.getFirst().signerName()).isEqualTo(signerName);
        assertThat(output.getAll())
                .contains("recorded an Anesthesia Consent at Visit " + visitId)
                .doesNotContain(signerName);
    }
}
