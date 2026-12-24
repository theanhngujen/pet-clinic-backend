package vn.phsms.customers;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.phsms.customers.CustomersApi.CURRENT_CUSTOMER;
import static vn.phsms.customers.CustomersApi.changePhoneNumber;
import static vn.phsms.customers.CustomersApi.createCustomer;
import static vn.phsms.customers.CustomersApi.currentCustomerId;
import static vn.phsms.customers.CustomersApi.nationalForm;
import static vn.phsms.customers.CustomersApi.requestChangePhoneNumber;
import static vn.phsms.customers.CustomersApi.requestCustomer;
import static vn.phsms.customers.CustomersApi.requestFindCustomers;
import static vn.phsms.customers.CustomersApi.versionOfCustomer;
import static vn.phsms.customers.PetsApi.addOwnPet;
import static vn.phsms.customers.PetsApi.addPetOfCustomer;
import static vn.phsms.customers.PetsApi.dog;
import static vn.phsms.customers.PetsApi.requestAddOwnPet;
import static vn.phsms.customers.PetsApi.requestAddPetOfCustomer;
import static vn.phsms.customers.PetsApi.requestMarkPet;
import static vn.phsms.customers.PetsApi.requestOwnPets;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.client.RestTestClient;
import vn.phsms.support.ApiTest;

/** Every test starts with a Customer, owner of the dog Vàng, whose phone number was mistyped at the front desk. */
class ChangePhoneNumberTest extends ApiTest {

    private final String mistyped = uniquePhoneNumber();
    private final String correct = uniquePhoneNumber();
    private RestTestClient customerServiceStaff;
    private UUID customerId;
    private UUID petId;

    @BeforeEach
    void createCustomerWithMistypedPhoneNumber() {
        customerServiceStaff = asNewStaffMember("CUSTOMER_SERVICE_STAFF");
        customerId = createCustomer(customerServiceStaff, "Hồ Ngọc Anh", mistyped);
        petId = addPetOfCustomer(customerServiceStaff, customerId, dog("Vàng"));
    }

    @Test
    void customer_is_found_by_the_new_phone_number_and_no_longer_by_the_old_one() {
        // given
        var version = versionOfCustomer(customerServiceStaff, customerId);

        // when
        var response = requestChangePhoneNumber(customerServiceStaff, customerId, nationalForm(correct), version);

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.phoneNumber").isEqualTo(correct);
        expectRecords(requestFindCustomers(customerServiceStaff, correct), customerId);
        expectRecords(requestFindCustomers(customerServiceStaff, mistyped));
    }

    @Test
    void customer_who_signs_in_with_the_new_phone_number_sees_their_pets() {
        // given
        changePhoneNumber(customerServiceStaff, customerId, correct);

        // when
        var customer = signedIn(signInCustomer(correct));

        // then
        expectRecords(requestOwnPets(customer), petId);
    }

    @Test
    void person_with_the_old_phone_number_loses_access_at_once_and_becomes_another_customer() {
        // given
        var stranger = signedIn(signInCustomer(mistyped));
        expectRecords(requestOwnPets(stranger), petId);

        // when
        changePhoneNumber(customerServiceStaff, customerId, correct);

        // then
        requestOwnPets(stranger).expectStatus().isUnauthorized();
        requestAddOwnPet(stranger, dog("Mực")).expectStatus().isUnauthorized();
        requestCustomer(customerServiceStaff, customerId)
                .expectBody()
                .jsonPath("$.hasCustomerAccount")
                .isEqualTo(false);
        var signedInAgain = signedIn(signInCustomer(mistyped));
        assertThat(currentCustomerId(signedInAgain)).isNotEqualTo(customerId);
        expectRecords(requestOwnPets(signedInAgain));
    }

    @Test
    void phone_number_is_taken_over_from_a_customer_who_signed_up_with_it_and_never_had_a_pet() {
        // given
        var signedUp = signedIn(signInCustomer(correct));
        var emptyCustomerId = currentCustomerId(signedUp);

        // when
        changePhoneNumber(customerServiceStaff, customerId, correct);

        // then
        expectRefused(requestCustomer(customerServiceStaff, emptyCustomerId), 404, "customer-not-found");
        signedUp.get().uri(CURRENT_CUSTOMER).exchange().expectStatus().isUnauthorized();
        var signedInAgain = signedIn(signInCustomer(correct));
        assertThat(currentCustomerId(signedInAgain)).isEqualTo(customerId);
        expectRecords(requestOwnPets(signedInAgain), petId);
    }

    @Test
    void phone_number_of_a_customer_who_ever_had_a_pet_is_refused_with_duplicate_phone() {
        // given
        var other = signedIn(signInCustomer(correct));
        requestMarkPet(other, addOwnPet(other, dog("Mực")), "mark-deceased")
                .expectStatus()
                .isOk();
        var version = versionOfCustomer(customerServiceStaff, customerId);

        // when
        var response = requestChangePhoneNumber(customerServiceStaff, customerId, correct, version);

        // then
        expectRefused(response, 409, "duplicate-phone");
        expectRecords(requestFindCustomers(customerServiceStaff, mistyped), customerId);
        other.get().uri(CURRENT_CUSTOMER).exchange().expectStatus().isOk();
    }

    @Test
    void phone_number_the_customer_already_has_changes_nothing_and_keeps_them_signed_in() {
        // given
        var customer = signedIn(signInCustomer(mistyped));
        var version = versionOfCustomer(customerServiceStaff, customerId);

        // when
        var response = requestChangePhoneNumber(customerServiceStaff, customerId, nationalForm(mistyped), version);

        // then
        response.expectStatus().isOk().expectBody().jsonPath("$.version").isEqualTo(version);
        expectRecords(requestOwnPets(customer), petId);
    }

    @Test
    void change_based_on_an_outdated_version_is_refused_with_concurrent_modification() {
        // given
        var readVersion = versionOfCustomer(customerServiceStaff, customerId);
        changePhoneNumber(customerServiceStaff, customerId, uniquePhoneNumber());

        // when
        var response = requestChangePhoneNumber(customerServiceStaff, customerId, correct, readVersion);

        // then
        expectRefused(response, 409, "concurrent-modification");
    }

    @Test
    void text_that_is_no_phone_number_is_refused() {
        // given
        var version = versionOfCustomer(customerServiceStaff, customerId);

        // when
        var response = requestChangePhoneNumber(customerServiceStaff, customerId, "0901 234", version);

        // then
        expectRefused(response, 400, "invalid-phone-number");
    }

    @Test
    void change_for_an_unknown_customer_answers_customer_not_found() {
        // given
        var unknownId = UUID.randomUUID();

        // when
        var response = requestChangePhoneNumber(customerServiceStaff, unknownId, correct, 0);

        // then
        expectRefused(response, 404, "customer-not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "VETERINARIAN", "CUSTOMER"})
    void only_customer_service_staff_change_a_phone_number(String role) {
        // given
        var notCustomerServiceStaff = signedInAs(role);

        // when
        var response = requestChangePhoneNumber(notCustomerServiceStaff, customerId, correct, 0);

        // then
        expectForbidden(response);
    }

    /**
     * A sign-in with the old phone number must not open a Customer Account that outlives the change. The sign-ins begin
     * at different moments, since only one that reads the Customer just before the change commits could do so.
     */
    @RepeatedTest(value = 5, failureThreshold = 1)
    void first_sign_ins_with_the_old_phone_number_during_the_change_leave_no_access_to_the_customer() throws Exception {
        // given
        var mistypedCustomers = new ArrayList<UUID>();
        var requests = new ArrayList<Callable<String>>();
        for (var i = 0; i < 24; i++) {
            var oldNumber = uniquePhoneNumber();
            var id = createCustomer(customerServiceStaff, "Hồ Ngọc Anh", oldNumber);
            mistypedCustomers.add(id);
            var startsAfter = Duration.ofMillis(i);
            requests.add(() -> {
                Thread.sleep(startsAfter);
                return signInCustomer(oldNumber);
            });
            requests.add(() -> statusOf(requestChangePhoneNumber(customerServiceStaff, id, uniquePhoneNumber(), 0)));
        }

        // when
        var results = atOnce(requests);

        // then
        assertThat(results).filteredOn(result -> result.equals("200 OK")).hasSize(24);
        for (var id : mistypedCustomers) {
            requestCustomer(customerServiceStaff, id)
                    .expectBody()
                    .jsonPath("$.hasCustomerAccount")
                    .isEqualTo(false);
        }
    }

    /** Either the Pet comes first and its Customer keeps the phone number, or the Customer is gone for the Pet. */
    @RepeatedTest(value = 5, failureThreshold = 1)
    void first_pet_added_while_the_phone_number_is_taken_over_is_never_lost() throws Exception {
        // given
        var requests = new ArrayList<Callable<String>>();
        for (var i = 0; i < 8; i++) {
            var wantedNumber = uniquePhoneNumber();
            var emptyId = createCustomer(customerServiceStaff, "Hồ Ngọc Anh", wantedNumber);
            var changedId = createCustomer(customerServiceStaff, "Hồ Ngọc Anh", uniquePhoneNumber());
            requests.add(() -> statusOf(requestAddPetOfCustomer(customerServiceStaff, emptyId, dog("Mực"))));
            requests.add(() -> statusOf(requestChangePhoneNumber(customerServiceStaff, changedId, wantedNumber, 0)));
        }

        // when
        var results = atOnce(requests);

        // then
        for (var i = 0; i < results.size(); i += 2) {
            assertThat(results.subList(i, i + 2))
                    .isIn(List.of("201 CREATED", "409 CONFLICT"), List.of("404 NOT_FOUND", "200 OK"));
        }
    }
}
