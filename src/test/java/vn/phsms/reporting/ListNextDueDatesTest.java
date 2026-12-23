package vn.phsms.reporting;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.clinics.ClinicsApi.createClinic;
import static vn.phsms.clinics.ClinicsApi.uniqueClinicName;
import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.reporting.ReportsApi.requestNextDueDates;
import static vn.phsms.visits.VisitsApi.requestPetVaccinations;
import static vn.phsms.visits.VisitsApi.requestVaccinate;
import static vn.phsms.visits.VisitsApi.startVisit;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;
import vn.phsms.support.ApiTest;

/**
 * Every test starts at 09:00 in Vietnam on Monday 1 June 2026 with a Vaccine whose next dose is due 30 days later, on 1
 * July, and the dog Vàng of Nguyễn Thị Hoa, which is not vaccinated yet.
 */
class ListNextDueDatesTest extends ApiTest {

    private String clinicName;
    private UUID clinicId;
    private String vaccineName;
    private UUID vaccineId;
    private String phoneNumber;
    private UUID customerId;
    private UUID petId;

    @BeforeEach
    void createVaccineAndPet() {
        clinicName = uniqueClinicName();
        clinicId = createClinic(asFirstAdmin(), clinicName).id();
        vaccineName = uniqueVaccineName();
        vaccineId = createVaccineForDogs(vaccineName, 30);
        var customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
        phoneNumber = uniquePhoneNumber();
        customerId = createCustomer(customerServiceStaff, "Nguyễn Thị Hoa", phoneNumber);
        petId = addPetOfCustomer(customerServiceStaff, customerId, dog("Vàng"));
    }

    @Test
    void admin_sees_the_next_due_dates_of_every_clinic_earliest_first() {
        // given
        var anotherClinicName = uniqueClinicName();
        var anotherClinicId = createClinic(asFirstAdmin(), anotherClinicName).id();
        var earlierVaccineName = uniqueVaccineName();
        var earlierVaccineId = createVaccineForDogs(earlierVaccineName, 21);
        vaccinateAt(clinicId, petId, vaccineId);
        vaccinateAt(anotherClinicId, petId, earlierVaccineId);

        // when
        var response = requestNextDueDates(asFirstAdmin(), "2026-07-01");

        // then
        assertThat(dueForPet(response))
                .containsExactly(
                        new NextDueDate(
                                "2026-06-22",
                                earlierVaccineId,
                                earlierVaccineName,
                                petId,
                                "Vàng",
                                customerId,
                                "Nguyễn Thị Hoa",
                                phoneNumber,
                                anotherClinicId,
                                anotherClinicName),
                        new NextDueDate(
                                "2026-07-01",
                                vaccineId,
                                vaccineName,
                                petId,
                                "Vàng",
                                customerId,
                                "Nguyễn Thị Hoa",
                                phoneNumber,
                                clinicId,
                                clinicName));
    }

    /** The later Vaccination is due on 20 July, so a report up to 1 July shows neither. */
    @Test
    void next_due_date_superseded_at_another_clinic_is_not_listed() {
        // given
        vaccinateAt(clinicId, petId, vaccineId);
        clock.set(Instant.parse("2026-06-20T02:00:00Z"));
        vaccinateAt(createUniqueClinic(), petId, vaccineId);

        // when
        var untilTheFirst = requestNextDueDates(asFirstAdmin(), "2026-07-01");
        var untilTheSecond = requestNextDueDates(asFirstAdmin(), "2026-07-20");

        // then
        assertThat(dueForPet(untilTheFirst)).isEmpty();
        assertThat(dueForPet(untilTheSecond))
                .extracting(NextDueDate::nextDueDate)
                .containsExactly("2026-07-20");
    }

    @Test
    void of_vaccinations_at_the_same_instant_the_one_still_due_in_the_vaccination_record_is_listed() {
        // given
        var veterinarian = createStaffMember("VETERINARIAN", clinicId);
        var signedInVeterinarian = signedIn(signIn(veterinarian.username(), veterinarian.password()));
        var visitId =
                startVisit(asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId), clinicId, petId, veterinarian.id());
        for (var nextDueDate : List.of("2026-06-22", "2026-06-23", "2026-06-24", "2026-06-25")) {
            requestVaccinate(signedInVeterinarian, visitId, Map.of("vaccineId", vaccineId, "nextDueDate", nextDueDate))
                    .expectStatus()
                    .isCreated();
        }

        // when
        var response = requestNextDueDates(asFirstAdmin(), "2026-07-01");

        // then
        var dueInReport = dueForPet(response);
        assertThat(dueInReport).hasSize(1);
        requestPetVaccinations(signedInVeterinarian, petId)
                .expectBody()
                .jsonPath("$[?(@.superseded == false)].nextDueDate")
                .isEqualTo(dueInReport.getFirst().nextDueDate());
    }

    /** The dates are those in Vietnam, where a day starts at 17:00 of the day before in UTC. */
    @ParameterizedTest
    @CsvSource({
        "2026-06-01T02:00:00Z, 2026-06-30, false",
        "2026-06-01T02:00:00Z, 2026-07-01, true",
        "2026-07-01T16:59:59Z, 2026-07-31, true",
        "2026-07-01T17:00:00Z, 2026-07-31, false"
    })
    void next_due_date_is_listed_from_today_to_the_last_date(Instant now, String to, boolean listed) {
        // given
        vaccinateAt(clinicId, petId, vaccineId);
        clock.set(now);

        // when
        var response = requestNextDueDates(asFirstAdmin(), to);

        // then
        assertThat(dueForPet(response)).hasSize(listed ? 1 : 0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"mark-deceased", "mark-no-longer-owned"})
    void pet_that_is_no_longer_active_has_no_next_due_date(String stateChange) {
        // given
        vaccinateAt(clinicId, petId, vaccineId);
        requestMarkPet(asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId), petId, stateChange)
                .expectStatus()
                .isOk();

        // when
        var response = requestNextDueDates(asFirstAdmin(), "2026-07-01");

        // then
        assertThat(dueForPet(response)).isEmpty();
    }

    @Test
    void customer_who_has_not_given_their_name_is_listed_without_it() {
        // given
        petId = addOwnPet(signedInAs("CUSTOMER"), dog("Mực"));
        vaccinateAt(clinicId, petId, vaccineId);

        // when
        var response = requestNextDueDates(asFirstAdmin(), "2026-07-01");

        // then
        assertThat(dueForPet(response)).singleElement().satisfies(due -> {
            assertThat(due.petName()).isEqualTo("Mực");
            assertThat(due.customerName()).isNull();
        });
    }

    @Test
    void last_date_before_today_is_refused() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = requestNextDueDates(admin, "2026-05-31");

        // then
        expectRefused(response, 400, "date-range-ends-before-start");
    }

    /** The lines of the Pet in the order of the report. Other tests share the database, so theirs are left out. */
    private List<NextDueDate> dueForPet(ResponseSpec response) {
        return response
                .expectStatus()
                .isOk()
                .returnResult(new ParameterizedTypeReference<List<NextDueDate>>() {})
                .getResponseBody()
                .stream()
                .filter(due -> due.petId().equals(petId))
                .toList();
    }

    /** One line of the report. */
    private record NextDueDate(
            String nextDueDate,
            UUID vaccineId,
            String vaccineName,
            UUID petId,
            String petName,
            UUID customerId,
            @Nullable String customerName,
            String phoneNumber,
            UUID clinicId,
            String clinicName) {}
}
