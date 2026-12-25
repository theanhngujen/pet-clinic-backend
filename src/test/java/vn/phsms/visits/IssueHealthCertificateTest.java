package vn.phsms.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.customers.CustomersApi.currentCustomerId;
import static vn.phsms.customers.CustomersApi.editCustomer;
import static vn.phsms.customers.MicrochipsApi.recordMicrochip;
import static vn.phsms.customers.MicrochipsApi.uniqueMicrochipNumber;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.visits.VisitsApi.completeVisit;
import static vn.phsms.visits.VisitsApi.healthCertificate;
import static vn.phsms.visits.VisitsApi.issueHealthCertificate;
import static vn.phsms.visits.VisitsApi.recordWeight;
import static vn.phsms.visits.VisitsApi.requestIssueHealthCertificate;
import static vn.phsms.visits.VisitsApi.startVisit;
import static vn.phsms.visits.VisitsApi.vaccinate;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class IssueHealthCertificateTest extends WithVisitForHealthCertificate {

    @Test
    void health_certificate_holds_what_is_known_about_the_pet_when_a_veterinarian_issues_it() {
        // given
        editCustomer(customerServiceStaff, customerId, "Nguyễn Thị Hoa", "5 Trần Phú, Huế");
        var microchipNumber = uniqueMicrochipNumber();
        recordMicrochip(customerServiceStaff, petId, microchipNumber);
        var rabies = uniqueVaccineName();
        vaccinateAt(createUniqueClinic(), petId, createVaccineForDogs(rabies, 365));
        var distemper = uniqueVaccineName();
        var distemperId = createVaccineForDogs(distemper, 21);
        // Half past midnight on 2 June in Vietnam, when it is still 1 June in UTC.
        clock.set(Instant.parse("2026-06-01T17:30:00Z"));
        var nextDay = signedIn(signIn(assigned.username(), assigned.password()));
        vaccinate(nextDay, visitId, distemperId);

        // when
        var response = requestIssueHealthCertificate(nextDay, visitId, healthCertificate("2026-06-12"));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.number")
                .value(String.class, number -> assertThat(number).matches("HC-2026-[0-9]{6,}"))
                .jsonPath("$.visitId")
                .isEqualTo(visitId.toString())
                .jsonPath("$.petId")
                .isEqualTo(petId.toString())
                .jsonPath("$.petName")
                .isEqualTo("Vàng")
                .jsonPath("$.species")
                .isEqualTo("DOG")
                .jsonPath("$.breed")
                .isEqualTo("Phú Quốc Ridgeback")
                .jsonPath("$.sex")
                .isEqualTo("MALE")
                .jsonPath("$.dateOfBirth")
                .isEqualTo("2023-04-15")
                .jsonPath("$.microchipNumber")
                .isEqualTo(microchipNumber)
                .jsonPath("$.weightKg")
                .isEqualTo(12.5)
                .jsonPath("$.customerName")
                .isEqualTo("Nguyễn Thị Hoa")
                .jsonPath("$.customerPhoneNumber")
                .isEqualTo(customerPhoneNumber)
                .jsonPath("$.customerAddress")
                .isEqualTo("5 Trần Phú, Huế")
                .jsonPath("$.vaccinations.length()")
                .isEqualTo(2)
                .jsonPath("$.vaccinations[0].vaccineName")
                .isEqualTo(distemper)
                .jsonPath("$.vaccinations[0].vaccinatedOn")
                .isEqualTo("2026-06-02")
                .jsonPath("$.vaccinations[0].nextDueDate")
                .isEqualTo("2026-06-23")
                .jsonPath("$.vaccinations[1].vaccineName")
                .isEqualTo(rabies)
                .jsonPath("$.vaccinations[1].vaccinatedOn")
                .isEqualTo("2026-06-01")
                .jsonPath("$.vaccinations[1].nextDueDate")
                .isEqualTo("2027-06-01")
                .jsonPath("$.findings")
                .isEqualTo("No clinical sign of contagious disease")
                .jsonPath("$.destinationCountry")
                .isEqualTo("Japan")
                .jsonPath("$.issuedOn")
                .isEqualTo("2026-06-02")
                .jsonPath("$.expiryDate")
                .isEqualTo("2026-06-12")
                .jsonPath("$.veterinarianId")
                .isEqualTo(assigned.id().toString())
                .jsonPath("$.veterinarianUsername")
                .isEqualTo(assigned.username())
                .jsonPath("$.clinicId")
                .isEqualTo(clinicId.toString())
                .jsonPath("$.clinicName")
                .isEqualTo(clinicName)
                .jsonPath("$.clinicAddress")
                .isEqualTo("1 Tran Hung Dao, Hoan Kiem, Ha Noi")
                .jsonPath("$.clinicPhone")
                .isEqualTo("024 3825 0000");
    }

    @Test
    void what_is_not_on_record_or_left_out_is_empty_on_the_health_certificate() {
        // given
        var otherPetId = addPetOfCustomer(customerServiceStaff, customerId, Map.of("name", "Mun", "species", "CAT"));
        var otherVisitId = startVisit(customerServiceStaff, clinicId, otherPetId, assigned.id());
        recordWeight(customerServiceStaff, otherVisitId, 4.35);

        // when
        var response = requestIssueHealthCertificate(
                veterinarian,
                otherVisitId,
                Map.of("findings", "Healthy", "destinationCountry", " ", "expiryDate", "2026-06-11"));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.petName")
                .isEqualTo("Mun")
                .jsonPath("$.species")
                .isEqualTo("CAT")
                .jsonPath("$.breed")
                .isEmpty()
                .jsonPath("$.sex")
                .isEmpty()
                .jsonPath("$.dateOfBirth")
                .isEmpty()
                .jsonPath("$.microchipNumber")
                .isEmpty()
                .jsonPath("$.customerAddress")
                .isEmpty()
                .jsonPath("$.vaccinations.length()")
                .isEqualTo(0)
                .jsonPath("$.destinationCountry")
                .isEmpty();
    }

    @Test
    void each_health_certificate_has_a_number_of_its_own_also_for_the_same_pet() {
        // when
        var first = issueHealthCertificate(veterinarian, visitId, "2026-06-11");
        var second = issueHealthCertificate(veterinarian, visitId, "2026-06-11");

        // then
        assertThat(second.number()).isNotEqualTo(first.number());
    }

    @Test
    void veterinarian_issues_and_signs_a_health_certificate_at_a_visit_assigned_to_a_colleague() {
        // given
        var colleague = createStaffMember("VETERINARIAN", clinicId);
        var signedInColleague = signedIn(signIn(colleague.username(), colleague.password()));

        // when
        var response = requestIssueHealthCertificate(signedInColleague, visitId, healthCertificate("2026-06-11"));

        // then
        response.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.veterinarianId")
                .isEqualTo(colleague.id().toString())
                .jsonPath("$.veterinarianUsername")
                .isEqualTo(colleague.username());
    }

    @Test
    void date_of_issue_is_the_local_date_in_vietnam_and_the_expiry_date_comes_after_it() {
        // given
        clock.set(Instant.parse("2026-06-01T17:30:00Z"));
        var afterMidnight = asNewStaffMember("VETERINARIAN", clinicId);

        // when
        var onTheDateOfIssue = requestIssueHealthCertificate(afterMidnight, visitId, healthCertificate("2026-06-02"));
        var aDayLater = requestIssueHealthCertificate(afterMidnight, visitId, healthCertificate("2026-06-03"));

        // then
        expectRefused(onTheDateOfIssue, 400, "expiry-date-not-after-date-of-issue");
        aDayLater
                .expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.issuedOn")
                .isEqualTo("2026-06-02")
                .jsonPath("$.expiryDate")
                .isEqualTo("2026-06-03");
    }

    @Test
    void expiry_date_that_is_not_after_the_date_of_issue_is_refused_and_nothing_is_issued() {
        // when
        var response = requestIssueHealthCertificate(veterinarian, visitId, healthCertificate("2026-05-31"));

        // then
        expectRefused(response, 400, "expiry-date-not-after-date-of-issue");
        expectNothingIssued();
    }

    @ParameterizedTest
    @ValueSource(strings = {"findings", "expiryDate"})
    void findings_and_expiry_date_are_required(String field) {
        // given
        var withoutIt = new HashMap<>(healthCertificate("2026-06-11"));
        withoutIt.remove(field);

        // when
        var response = requestIssueHealthCertificate(veterinarian, visitId, withoutIt);

        // then
        expectInvalid(response, field);
        expectNothingIssued();
    }

    @ParameterizedTest
    @CsvSource({"findings, 0", "findings, 4001", "destinationCountry, 101"})
    void blank_findings_and_texts_that_are_too_long_are_refused(String field, int letters) {
        // given
        var certificate = new HashMap<>(healthCertificate("2026-06-11"));
        certificate.put(field, letters == 0 ? " " : "a".repeat(letters));

        // when
        var response = requestIssueHealthCertificate(veterinarian, visitId, certificate);

        // then
        expectInvalid(response, field);
        expectNothingIssued();
    }

    @Test
    void visit_without_a_recorded_weight_takes_no_health_certificate() {
        // given
        var unweighed = startVisit(customerServiceStaff, clinicId, petId, assigned.id());

        // when
        var response = requestIssueHealthCertificate(veterinarian, unweighed, healthCertificate("2026-06-11"));

        // then
        expectRefused(response, 409, "weight-not-recorded");
        expectNothingIssued(unweighed);
    }

    @Test
    void pet_of_a_customer_without_a_name_gets_no_health_certificate_until_they_give_one() {
        // given
        var signedUp = signedInAs("CUSTOMER");
        var otherPetId = addOwnPet(signedUp, dog("Mực"));
        var otherVisitId = startVisit(customerServiceStaff, clinicId, otherPetId, assigned.id());
        recordWeight(customerServiceStaff, otherVisitId, 12.5);

        // when
        var withoutName = requestIssueHealthCertificate(veterinarian, otherVisitId, healthCertificate("2026-06-11"));
        editCustomer(customerServiceStaff, currentCustomerId(signedUp), "Bùi Văn Hùng", "");
        var withName = requestIssueHealthCertificate(veterinarian, otherVisitId, healthCertificate("2026-06-11"));

        // then
        expectRefused(withoutName, 409, "customer-name-not-given");
        withName.expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.customerName")
                .isEqualTo("Bùi Văn Hùng");
    }

    @ParameterizedTest
    @ValueSource(strings = {"mark-deceased", "mark-no-longer-owned"})
    void pet_that_is_no_longer_active_gets_no_health_certificate(String stateChange) {
        // given
        requestMarkPet(customerServiceStaff, petId, stateChange).expectStatus().isOk();

        // when
        var response = requestIssueHealthCertificate(veterinarian, visitId, healthCertificate("2026-06-11"));

        // then
        expectRefused(response, 409, "pet-not-active");
        expectNothingIssued();
    }

    @Test
    void completed_visit_takes_no_health_certificate() {
        // given
        completeVisit(customerServiceStaff, visitId);

        // when
        var response = requestIssueHealthCertificate(veterinarian, visitId, healthCertificate("2026-06-11"));

        // then
        expectRefused(response, 409, "visit-not-open");
        expectNothingIssued();
    }

    @Test
    void visit_of_another_clinic_and_an_unknown_one_are_refused_with_visit_not_found() {
        // given
        var veterinarianOfAnotherClinic = asNewStaffMember("VETERINARIAN");
        var certificate = healthCertificate("2026-06-11");

        // when
        var atAnotherClinic = requestIssueHealthCertificate(veterinarianOfAnotherClinic, visitId, certificate);
        var atUnknown = requestIssueHealthCertificate(veterinarian, UUID.randomUUID(), certificate);

        // then
        expectRefused(atAnotherClinic, 404, "visit-not-found");
        expectRefused(atUnknown, 404, "visit-not-found");
        expectNothingIssued();
    }

    @ParameterizedTest
    @ValueSource(strings = {"CUSTOMER_SERVICE_STAFF", "ADMIN", "CUSTOMER"})
    void only_a_veterinarian_issues_a_health_certificate(String role) {
        // given
        var notAVeterinarian = role.equals("CUSTOMER_SERVICE_STAFF") ? customerServiceStaff : signedInAs(role);

        // when
        var response = requestIssueHealthCertificate(notAVeterinarian, visitId, healthCertificate("2026-06-11"));

        // then
        expectForbidden(response);
        expectNothingIssued();
    }
}
