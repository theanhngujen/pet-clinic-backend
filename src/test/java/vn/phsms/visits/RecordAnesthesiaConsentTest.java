package vn.phsms.visits;

import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static vn.phsms.customers.PetPhotosApi.photoOf;
import static vn.phsms.customers.PetPhotosApi.readFromStorage;
import static vn.phsms.visits.VisitsApi.anesthesiaConsent;
import static vn.phsms.visits.VisitsApi.anesthesiaConsentsAt;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.recordAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestConsentPhotoUpload;
import static vn.phsms.visits.VisitsApi.requestRecordAnesthesiaConsent;
import static vn.phsms.visits.VisitsApi.uploadConsentPhoto;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;
import vn.phsms.visits.VisitsApi.AnesthesiaConsent;

/** Every test starts at 09:00 in Vietnam on Monday 1 June 2026, with an open walk-in Visit. */
class RecordAnesthesiaConsentTest extends ApiTest {

    private UUID clinicId;
    private RestTestClient customerServiceStaff;
    private UUID visitId;

    @BeforeEach
    void startWalkInVisit() {
        clinicId = createUniqueClinic();
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        visitId = startWalkInVisitOfNewPet(customerServiceStaff, clinicId);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "VETERINARIAN"})
    void staff_record_who_signed_the_anesthesia_consent_and_when_with_a_photo_of_the_paper(String role)
            throws Exception {
        // given
        var recorder = createStaffMember(role, clinicId);
        var staffMember = signedIn(signIn(recorder.username(), recorder.password()));
        var photoId = uploadConsentPhoto(staffMember, visitId, photoOf("the signed paper"));

        // when
        var response = requestRecordAnesthesiaConsent(
                staffMember, visitId, anesthesiaConsent("Nguyễn Thị Hoa", "2026-06-01T08:45", photoId));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.visitId")
                .isEqualTo(visitId.toString())
                .jsonPath("$.signerName")
                .isEqualTo("Nguyễn Thị Hoa")
                .jsonPath("$.signedAt")
                .isEqualTo("2026-06-01T08:45")
                .jsonPath("$.recordedBy")
                .isEqualTo(recorder.id().toString())
                .jsonPath("$.recordedByUsername")
                .isEqualTo(recorder.username())
                .jsonPath("$.recordedAt")
                .isEqualTo("2026-06-01T02:00:00Z")
                .jsonPath("$.replacedAt")
                .isEmpty();
        var photoUrl = anesthesiaConsentsAt(staffMember, visitId).getFirst().photoUrl();
        assertThat(readFromStorage(photoUrl).body()).isEqualTo(photoOf("the signed paper"));
    }

    @Test
    void another_anesthesia_consent_replaces_the_one_in_force_and_the_earlier_ones_stay_readable() throws Exception {
        // given
        var first = createStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        var second = createStaffMember("VETERINARIAN", clinicId);
        recordAnesthesiaConsent(signedIn(signIn(first.username(), first.password())), visitId, "Nguyễn Thị Hao");
        clock.advance(Duration.ofMinutes(1));
        recordAnesthesiaConsent(signedIn(signIn(second.username(), second.password())), visitId, "Nguyễn Thị Hoà");
        clock.advance(Duration.ofMinutes(1));

        // when
        recordAnesthesiaConsent(signedIn(signIn(first.username(), first.password())), visitId, "Nguyễn Thị Hoa");

        // then
        var firstRecordedAt = Instant.parse("2026-06-01T02:00:00Z");
        var secondRecordedAt = Instant.parse("2026-06-01T02:01:00Z");
        var thirdRecordedAt = Instant.parse("2026-06-01T02:02:00Z");
        var consents = anesthesiaConsentsAt(customerServiceStaff, visitId);
        assertThat(consents)
                .extracting(
                        AnesthesiaConsent::signerName,
                        AnesthesiaConsent::recordedByUsername,
                        AnesthesiaConsent::recordedAt,
                        AnesthesiaConsent::replacedAt)
                .containsExactly(
                        tuple("Nguyễn Thị Hoa", first.username(), thirdRecordedAt, null),
                        tuple("Nguyễn Thị Hoà", second.username(), secondRecordedAt, thirdRecordedAt),
                        tuple("Nguyễn Thị Hao", first.username(), firstRecordedAt, secondRecordedAt));
        assertThat(readFromStorage(consents.getLast().photoUrl()).body())
                .isEqualTo(photoOf("the paper signed by Nguyễn Thị Hao"));
    }

    @Test
    void anesthesia_consent_without_the_name_of_the_signer_is_refused() throws Exception {
        // given
        var photoId = uploadConsentPhoto(customerServiceStaff, visitId, photoOf("the signed paper"));
        var signedAt = "2026-06-01T08:45";

        // when
        var leftOut = requestRecordAnesthesiaConsent(
                customerServiceStaff, visitId, Map.of("signedAt", signedAt, "photoId", photoId));
        var blank = requestRecordAnesthesiaConsent(
                customerServiceStaff, visitId, anesthesiaConsent(" ", signedAt, photoId));
        var tooLong = requestRecordAnesthesiaConsent(
                customerServiceStaff, visitId, anesthesiaConsent("a".repeat(201), signedAt, photoId));

        // then
        for (var response : new ResponseSpec[] {leftOut, blank, tooLong}) {
            response.expectStatus()
                    .isBadRequest()
                    .expectBody()
                    .jsonPath("$.code")
                    .isEqualTo("validation-failed")
                    .jsonPath("$.errors[0].field")
                    .isEqualTo("signerName");
        }
        assertThat(anesthesiaConsentsAt(customerServiceStaff, visitId)).isEmpty();
    }

    @Test
    void anesthesia_consent_is_signed_now_or_earlier_but_not_in_the_future() throws Exception {
        // given
        var photoId = uploadConsentPhoto(customerServiceStaff, visitId, photoOf("the signed paper"));

        // when
        var inTheFuture = requestRecordAnesthesiaConsent(
                customerServiceStaff, visitId, anesthesiaConsent("Nguyễn Thị Hoa", "2026-06-01T09:01", photoId));
        var now = requestRecordAnesthesiaConsent(
                customerServiceStaff, visitId, anesthesiaConsent("Nguyễn Thị Hoa", "2026-06-01T09:00", photoId));

        // then
        expectRefused(inTheFuture, 400, "signing-time-in-future");
        now.expectStatus().isCreated();
    }

    @Test
    void photo_that_was_not_uploaded_for_this_visit_is_refused_with_photo_not_uploaded() throws Exception {
        // given
        var ofAnotherVisit = uploadConsentPhoto(
                customerServiceStaff,
                startWalkInVisitOfNewPet(customerServiceStaff, clinicId),
                photoOf("the paper of another Visit"));

        // when
        var unknown = requestRecordAnesthesiaConsent(
                customerServiceStaff,
                visitId,
                anesthesiaConsent("Nguyễn Thị Hoa", "2026-06-01T08:45", UUID.randomUUID()));
        var another = requestRecordAnesthesiaConsent(
                customerServiceStaff, visitId, anesthesiaConsent("Nguyễn Thị Hoa", "2026-06-01T08:45", ofAnotherVisit));

        // then
        expectRefused(unknown, 409, "photo-not-uploaded");
        expectRefused(another, 409, "photo-not-uploaded");
        assertThat(anesthesiaConsentsAt(customerServiceStaff, visitId)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"image/jpeg, 10000000", "image/png, 10000000", "image/webp, 10000000"})
    void photo_of_the_signed_paper_has_the_types_and_the_size_a_pet_photo_may_have(String contentType, long sizeBytes) {
        // when
        var accepted = requestConsentPhotoUpload(customerServiceStaff, visitId, contentType, sizeBytes);
        var tooLarge = requestConsentPhotoUpload(customerServiceStaff, visitId, contentType, sizeBytes + 1);
        var ofAnotherType = requestConsentPhotoUpload(customerServiceStaff, visitId, "application/pdf", sizeBytes);

        // then
        accepted.expectStatus().isOk();
        expectRefused(tooLarge, 400, "validation-failed");
        expectRefused(ofAnotherType, 400, "photo-type-not-supported");
    }

    @Test
    void completed_visit_takes_no_other_anesthesia_consent() throws Exception {
        // given
        recordAnesthesiaConsent(customerServiceStaff, visitId, "Nguyễn Thị Hoa");
        var photoId = uploadConsentPhoto(customerServiceStaff, visitId, photoOf("another paper"));
        recordWeight(customerServiceStaff, visitId, 4.35);
        completeVisit(customerServiceStaff, visitId);

        // when
        var upload = requestConsentPhotoUpload(customerServiceStaff, visitId, "image/jpeg", 1000);
        var response = requestRecordAnesthesiaConsent(
                customerServiceStaff, visitId, anesthesiaConsent("Lê Văn Nam", "2026-06-01T08:45", photoId));

        // then
        expectRefused(upload, 409, "visit-not-open");
        expectRefused(response, 409, "visit-not-open");
        assertThat(anesthesiaConsentsAt(customerServiceStaff, visitId))
                .extracting(AnesthesiaConsent::signerName)
                .containsExactly("Nguyễn Thị Hoa");
    }

    @Test
    void visit_of_another_clinic_and_an_unknown_one_are_refused_with_visit_not_found() throws Exception {
        // given
        var photoId = uploadConsentPhoto(customerServiceStaff, visitId, photoOf("the signed paper"));
        var consent = anesthesiaConsent("Nguyễn Thị Hoa", "2026-06-01T08:45", photoId);
        var staffOfAnotherClinic = asNewStaffMember("VETERINARIAN");

        // when
        var uploadAtAnotherClinic = requestConsentPhotoUpload(staffOfAnotherClinic, visitId, "image/jpeg", 1000);
        var atAnotherClinic = requestRecordAnesthesiaConsent(staffOfAnotherClinic, visitId, consent);
        var uploadAtUnknown = requestConsentPhotoUpload(customerServiceStaff, UUID.randomUUID(), "image/jpeg", 1000);
        var atUnknown = requestRecordAnesthesiaConsent(customerServiceStaff, UUID.randomUUID(), consent);

        // then
        expectRefused(uploadAtAnotherClinic, 404, "visit-not-found");
        expectRefused(atAnotherClinic, 404, "visit-not-found");
        expectRefused(uploadAtUnknown, 404, "visit-not-found");
        expectRefused(atUnknown, 404, "visit-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "CUSTOMER"})
    void neither_admins_nor_customers_record_an_anesthesia_consent(String role) throws Exception {
        // given
        var photoId = uploadConsentPhoto(customerServiceStaff, visitId, photoOf("the signed paper"));
        var notStaffOfAClinic = signedInAs(role);

        // when
        var upload = requestConsentPhotoUpload(notStaffOfAClinic, visitId, "image/jpeg", 1000);
        var response = requestRecordAnesthesiaConsent(
                notStaffOfAClinic, visitId, anesthesiaConsent("Nguyễn Thị Hoa", "2026-06-01T08:45", photoId));

        // then
        expectForbidden(upload);
        expectForbidden(response);
    }

    @RepeatedTest(value = 5, failureThreshold = 1)
    void only_one_of_several_anesthesia_consents_recorded_at_once_is_in_force() throws Exception {
        // given
        var photoId = uploadConsentPhoto(customerServiceStaff, visitId, photoOf("the signed paper"));
        var consent = anesthesiaConsent("Nguyễn Thị Hoa", "2026-06-01T08:45", photoId);
        Callable<String> recording =
                () -> statusOf(requestRecordAnesthesiaConsent(customerServiceStaff, visitId, consent));

        // when
        var answers = atOnce(nCopies(4, recording));

        // then
        assertThat(answers).containsOnly("201 CREATED");
        assertThat(anesthesiaConsentsAt(customerServiceStaff, visitId))
                .hasSize(4)
                .filteredOn(recorded -> recorded.replacedAt() == null)
                .hasSize(1);
    }
}
