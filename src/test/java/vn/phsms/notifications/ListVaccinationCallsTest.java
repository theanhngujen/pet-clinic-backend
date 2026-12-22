package vn.phsms.notifications;

import static vn.phsms.catalog.CatalogApi.uniqueVaccineName;
import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.notifications.NotificationsApi.registerDevice;
import static vn.phsms.notifications.NotificationsApi.requestVaccinationCalls;
import static vn.phsms.notifications.NotificationsApi.uniquePushToken;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.ResponseSpec;

/**
 * Every test starts with Nguyễn Thị Hoa, a Customer without a Customer Account, whose dog Vàng was vaccinated on 1 June
 * and is due again on 1 July.
 */
class ListVaccinationCallsTest extends WithVaccinatingClinic {

    private String phoneNumber;
    private UUID customerId;
    private UUID petId;

    @BeforeEach
    void vaccinatePet() {
        var customerServiceStaff = customerServiceStaff();
        phoneNumber = uniquePhoneNumber();
        customerId = createCustomer(customerServiceStaff, "Nguyễn Thị Hoa", phoneNumber);
        petId = addPetOfCustomer(customerServiceStaff, customerId, dog("Vàng"));
        vaccinateAt(clinicId, petId, vaccineId);
    }

    @Test
    void customer_without_a_customer_account_is_listed_with_their_phone_number() {
        // given
        clock.set(THREE_DAYS_BEFORE);

        // when
        var response = requestVaccinationCalls(customerServiceStaff(), clinicId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(1)
                .jsonPath("$[0].vaccinationId")
                .isNotEmpty()
                .jsonPath("$[0].customerId")
                .isEqualTo(customerId.toString())
                .jsonPath("$[0].customerName")
                .isEqualTo("Nguyễn Thị Hoa")
                .jsonPath("$[0].phoneNumber")
                .isEqualTo(phoneNumber)
                .jsonPath("$[0].petId")
                .isEqualTo(petId.toString())
                .jsonPath("$[0].petName")
                .isEqualTo("Vàng")
                .jsonPath("$[0].vaccineName")
                .isEqualTo(vaccineName)
                .jsonPath("$[0].nextDueDate")
                .isEqualTo("2026-07-01");
    }

    @Test
    void customer_with_a_customer_account_is_listed_until_they_register_a_device() {
        // given
        clock.set(THREE_DAYS_BEFORE);
        var customer = signedIn(signInCustomer(phoneNumber));

        // when
        var withoutDevice = requestVaccinationCalls(customerServiceStaff(), clinicId);
        registerDevice(customer, uniquePushToken(), "ENGLISH");
        var withDevice = requestVaccinationCalls(customerServiceStaff(), clinicId);

        // then
        expectListedPets(withoutDevice, "Vàng");
        expectNoCalls(withDevice);
    }

    @Test
    void customer_who_uninstalled_the_app_is_listed_once_their_reminder_did_not_arrive() {
        // given
        clock.set(THREE_DAYS_BEFORE);
        var pushToken = uniquePushToken();
        registerDevice(signedIn(signInCustomer(phoneNumber)), pushToken, "ENGLISH");
        pushSender.uninstallApp(pushToken);

        // when
        remindOfVaccinations();

        // then
        expectListedPets(requestVaccinationCalls(customerServiceStaff(), clinicId), "Vàng");
    }

    @Test
    void customer_who_has_not_given_their_name_is_listed_without_it() {
        // given
        var anotherClinicId = createUniqueClinic();
        vaccinateAt(anotherClinicId, addOwnPet(signedInAs("CUSTOMER"), dog("Mực")), vaccineId);
        clock.set(THREE_DAYS_BEFORE);

        // when
        var response =
                requestVaccinationCalls(asNewStaffMember("CUSTOMER_SERVICE_STAFF", anotherClinicId), anotherClinicId);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[0].petName")
                .isEqualTo("Mực")
                .jsonPath("$[0].customerName")
                .isEqualTo(null);
    }

    /** The dates are those in Vietnam, where a day starts at 17:00 of the day before in UTC. */
    @ParameterizedTest
    @CsvSource({
        "2026-06-23T16:59:59Z, false",
        "2026-06-23T17:00:00Z, true",
        "2026-07-01T16:59:59Z, true",
        "2026-07-01T17:00:00Z, false"
    })
    void next_due_date_is_listed_from_seven_days_before_until_it_has_passed(Instant now, boolean listed) {
        // given
        clock.set(now);

        // when
        var response = requestVaccinationCalls(customerServiceStaff(), clinicId);

        // then
        if (listed) {
            expectListedPets(response, "Vàng");
        } else {
            expectNoCalls(response);
        }
    }

    @Test
    void earliest_next_due_date_is_listed_first() {
        // given
        var laterVaccineId = createVaccineForDogs(uniqueVaccineName(), 32);
        var earlierVaccineId = createVaccineForDogs(uniqueVaccineName(), 28);
        vaccinateAt(clinicId, addPetOfCustomer(customerServiceStaff(), customerId, dog("Mực")), laterVaccineId);
        vaccinateAt(clinicId, addPetOfCustomer(customerServiceStaff(), customerId, dog("Đốm")), earlierVaccineId);
        clock.set(THREE_DAYS_BEFORE);

        // when
        var response = requestVaccinationCalls(customerServiceStaff(), clinicId);

        // then
        expectListedPets(response, "Đốm", "Vàng", "Mực");
    }

    @Test
    void superseded_next_due_date_is_not_listed() {
        // given
        clock.advance(Duration.ofDays(20));
        vaccinateAt(clinicId, petId, vaccineId);
        clock.set(THREE_DAYS_BEFORE);

        // when
        var response = requestVaccinationCalls(customerServiceStaff(), clinicId);

        // then
        expectNoCalls(response);
    }

    @ParameterizedTest
    @ValueSource(strings = {"mark-deceased", "mark-no-longer-owned"})
    void pet_that_is_no_longer_active_is_not_listed(String stateChange) {
        // given
        requestMarkPet(customerServiceStaff(), petId, stateChange)
                .expectStatus()
                .isOk();
        clock.set(THREE_DAYS_BEFORE);

        // when
        var response = requestVaccinationCalls(customerServiceStaff(), clinicId);

        // then
        expectNoCalls(response);
    }

    @Test
    void each_clinic_calls_the_customers_whose_pets_it_vaccinated() {
        // given
        var anotherClinicId = createUniqueClinic();
        clock.set(THREE_DAYS_BEFORE);
        var staffOfAnotherClinic = asNewStaffMember("CUSTOMER_SERVICE_STAFF", anotherClinicId);

        // when
        var ownCalls = requestVaccinationCalls(staffOfAnotherClinic, anotherClinicId);
        var callsOfAnotherClinic = requestVaccinationCalls(staffOfAnotherClinic, clinicId);

        // then
        expectNoCalls(ownCalls);
        expectRefused(callsOfAnotherClinic, 403, "not-your-clinic");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER"})
    void only_customer_service_staff_list_vaccination_calls(String role) {
        // given
        var notCustomerServiceStaff = signedInAs(role);

        // when
        var response = requestVaccinationCalls(notCustomerServiceStaff, clinicId);

        // then
        expectForbidden(response);
    }

    /** Signed in anew each time: an access token expires when a test moves the clock. */
    private RestTestClient customerServiceStaff() {
        return asNewStaffMember("CUSTOMER_SERVICE_STAFF", clinicId);
    }

    private static void expectListedPets(ResponseSpec response, String... petNames) {
        var body = response.expectStatus().isOk().expectBody();
        body.jsonPath("$.length()").isEqualTo(petNames.length);
        for (var i = 0; i < petNames.length; i++) {
            body.jsonPath("$[" + i + "].petName").isEqualTo(petNames[i]);
        }
    }

    private static void expectNoCalls(ResponseSpec response) {
        response.expectStatus().isOk().expectBody().json("[]", JsonCompareMode.STRICT);
    }
}
