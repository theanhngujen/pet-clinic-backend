package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.issueHealthCertificate;
import static vn.phsms.visits.VisitsApi.requestOwnPetHealthCertificates;
import static vn.phsms.visits.VisitsApi.requestPetHealthCertificates;
import static vn.phsms.visits.VisitsApi.requestRevokeHealthCertificate;
import static vn.phsms.visits.VisitsApi.revokeHealthCertificate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import vn.phsms.visits.VisitsApi.HealthCertificate;

/** Every test starts with a Health Certificate issued on 1 June 2026 at an open Visit, which expires on 11 June. */
class RevokeHealthCertificateTest extends WithVisitForHealthCertificate {

    private HealthCertificate issued;

    @BeforeEach
    void issue() {
        issued = issueHealthCertificate(veterinarian, visitId, "2026-06-11");
    }

    @Test
    void any_veterinarian_of_the_clinic_revokes_a_health_certificate_which_records_who_did_when_and_why() {
        // given
        var colleague = createStaffMember("VETERINARIAN", clinicId);
        // Half past midnight on 3 June in Vietnam, when it is still 2 June in UTC.
        clock.set(Instant.parse("2026-06-02T17:30:00Z"));
        var signedInColleague = signedIn(signIn(colleague.username(), colleague.password()));

        // when
        var response = requestRevokeHealthCertificate(signedInColleague, visitId, issued.id(), " Wrong Microchip ");

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isEqualTo(issued.id().toString())
                .jsonPath("$.revokedOn")
                .isEqualTo("2026-06-03")
                .jsonPath("$.revocationReason")
                .isEqualTo("Wrong Microchip")
                .jsonPath("$.revokedBy")
                .isEqualTo(colleague.id().toString())
                .jsonPath("$.revokedByUsername")
                .isEqualTo(colleague.username());
    }

    @ParameterizedTest
    @ValueSource(strings = {"VETERINARIAN", "CUSTOMER_SERVICE_STAFF", "ADMIN"})
    void staff_of_every_clinic_and_admins_read_a_revoked_health_certificate_with_the_reason(String role) {
        // given
        var revoked = requestRevokeHealthCertificate(veterinarian, visitId, issued.id(), "Wrong Microchip")
                .expectStatus()
                .isOk()
                .returnResult(String.class)
                .getResponseBody();

        // when
        var response = requestPetHealthCertificates(signedInAs(role), petId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .json("[" + revoked + "]", JsonCompareMode.STRICT)
                .jsonPath("$[0].revocationReason")
                .isEqualTo("Wrong Microchip");
    }

    @Test
    void customer_reads_that_and_when_a_health_certificate_was_revoked_but_not_why_or_by_whom() {
        // given
        clock.advance(Duration.ofDays(1));
        revokeHealthCertificate(asNewStaffMember("VETERINARIAN", clinicId), visitId, issued);
        var customer = signedIn(signInCustomer(customerPhoneNumber));

        // when
        var response = requestOwnPetHealthCertificates(customer, petId);

        // then
        expectRecords(response, issued.id())
                .jsonPath("$[0].revokedOn")
                .isEqualTo("2026-06-02")
                .jsonPath("$[0].revocationReason")
                .doesNotExist()
                .jsonPath("$[0].revokedBy")
                .doesNotExist()
                .jsonPath("$[0].revokedByUsername")
                .doesNotExist();
    }

    @Test
    void health_certificate_is_revoked_at_any_time_also_when_it_expired_and_its_pet_is_no_longer_active() {
        // given
        completeVisit(customerServiceStaff, visitId);
        requestMarkPet(customerServiceStaff, petId, "mark-deceased")
                .expectStatus()
                .isOk();
        clock.advance(Duration.ofDays(30));
        var colleague = asNewStaffMember("VETERINARIAN", clinicId);

        // when
        revokeHealthCertificate(colleague, visitId, issued);

        // then
        expectRecords(requestPetHealthCertificates(colleague, petId), issued.id())
                .jsonPath("$[0].revokedOn")
                .isEqualTo("2026-07-01")
                .jsonPath("$[0].revocationReason")
                .isEqualTo("Wrong expiry date");
    }

    @Test
    void second_revocation_is_refused_and_changes_nothing_about_the_first() {
        // given
        revokeHealthCertificate(veterinarian, visitId, issued);
        var first = records(requestPetHealthCertificates(customerServiceStaff, petId));
        clock.advance(Duration.ofDays(1));
        var colleague = asNewStaffMember("VETERINARIAN", clinicId);

        // when
        var response = requestRevokeHealthCertificate(colleague, visitId, issued.id(), "Wrong Microchip");

        // then
        expectRefused(response, 409, "health-certificate-already-revoked");
        assertThat(records(requestPetHealthCertificates(colleague, petId))).isEqualTo(first);
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void only_the_first_of_several_revocations_sent_at_once_counts() throws Exception {
        // given
        var reasons = List.of("Wrong Microchip", "Wrong expiry date", "Wrong findings", "Wrong country");
        var revoking = reasons.stream()
                .<Callable<String>>map(reason ->
                        () -> codeOf(requestRevokeHealthCertificate(veterinarian, visitId, issued.id(), reason)))
                .toList();

        // when
        var answers = atOnce(revoking);

        // then
        assertThat(answers)
                .containsExactlyInAnyOrder(
                        "accepted",
                        "health-certificate-already-revoked",
                        "health-certificate-already-revoked",
                        "health-certificate-already-revoked");
        expectRecords(requestPetHealthCertificates(customerServiceStaff, petId), issued.id())
                .jsonPath("$[0].revocationReason")
                .isEqualTo(reasons.get(answers.indexOf("accepted")));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 501})
    void blank_reason_and_one_that_is_too_long_are_refused(int letters) {
        // given
        var reason = letters == 0 ? " " : "a".repeat(letters);

        // when
        var response = requestRevokeHealthCertificate(veterinarian, visitId, issued.id(), reason);

        // then
        expectInvalid(response, "reason");
        expectNotRevoked();
    }

    @Test
    void revocation_without_a_reason_is_refused() {
        // when
        var response = requestRevokeHealthCertificate(veterinarian, visitId, issued.id(), Map.of());

        // then
        expectInvalid(response, "reason");
        expectNotRevoked();
    }

    @Test
    void veterinarian_of_another_clinic_cannot_revoke_a_health_certificate() {
        // given
        var veterinarianOfAnotherClinic = asNewStaffMember("VETERINARIAN");

        // when
        var response = requestRevokeHealthCertificate(veterinarianOfAnotherClinic, visitId, issued.id(), "Wrong date");

        // then
        expectRefused(response, 404, "visit-not-found");
        expectNotRevoked();
    }

    @Test
    void health_certificate_is_revoked_only_at_the_visit_it_was_issued_at() {
        // given
        var anotherVisitId = startWalkInVisitOfNewPet(customerServiceStaff, clinicId);

        // when
        var atAnotherVisit = requestRevokeHealthCertificate(veterinarian, anotherVisitId, issued.id(), "Wrong date");
        var unknown = requestRevokeHealthCertificate(veterinarian, visitId, UUID.randomUUID(), "Wrong date");

        // then
        expectRefused(atAnotherVisit, 404, "health-certificate-not-found");
        expectRefused(unknown, 404, "health-certificate-not-found");
        expectNotRevoked();
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "ADMIN", "CUSTOMER"})
    void only_a_veterinarian_revokes_a_health_certificate(String role) {
        // given
        var notAVeterinarian = role.equals("CUSTOMER_SERVICE_STAFF") ? customerServiceStaff : signedInAs(role);

        // when
        var response = requestRevokeHealthCertificate(notAVeterinarian, visitId, issued.id(), "Wrong date");

        // then
        expectForbidden(response);
        expectNotRevoked();
    }

    /** Fails the test unless the Health Certificate still holds and the Visit still charges its Service. */
    private void expectNotRevoked() {
        expectRecords(requestPetHealthCertificates(customerServiceStaff, petId), issued.id())
                .jsonPath("$[0].revokedOn")
                .isEmpty();
        expectRecords(servicesPerformed(), issued.servicePerformedId());
    }
}
