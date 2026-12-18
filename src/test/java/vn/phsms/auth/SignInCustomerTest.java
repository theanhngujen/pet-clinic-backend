package vn.phsms.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import vn.phsms.support.ApiTest;

class SignInCustomerTest extends ApiTest {

    private static final String CURRENT_CUSTOMER = "/api/v1/customers/me";

    @Test
    void verified_firebase_id_token_is_exchanged_for_an_access_token_of_the_customer_with_that_phone_number() {
        // given
        var phoneNumber = uniquePhoneNumber();
        var idToken = firebaseTokenVerifier.issueToken(phoneNumber);

        // when
        var response = requestCustomerSignIn(idToken);

        // then
        var signedInCustomer = response.expectStatus()
                .isOk()
                .expectBody(SignedIn.class)
                .returnResult()
                .getResponseBody();
        assertThat(signedInCustomer).isNotNull();
        assertThat(signedInCustomer.tokenType()).isEqualTo("Bearer");
        assertThat(signedInCustomer.expiresIn()).isEqualTo(900);
        signedIn(signedInCustomer.accessToken())
                .get()
                .uri(CURRENT_CUSTOMER)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.phoneNumber")
                .isEqualTo(phoneNumber);
    }

    @Test
    void firebase_id_token_that_does_not_verify_is_rejected_with_invalid_firebase_token() {
        // given
        var forgedIdToken = "not-a-firebase-id-token";

        // when
        var response = requestCustomerSignIn(forgedIdToken);

        // then
        response.expectStatus()
                .isUnauthorized()
                .expectHeader()
                .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("invalid-firebase-token");
    }

    @Test
    void signing_in_twice_with_the_same_phone_number_reaches_the_same_customer() {
        // given
        var phoneNumber = uniquePhoneNumber();
        var firstCustomerId = currentCustomerId(signInCustomer(phoneNumber));

        // when
        var secondCustomerId = currentCustomerId(signInCustomer(phoneNumber));

        // then
        assertThat(secondCustomerId).isEqualTo(firstCustomerId);
    }

    @Test
    void customers_with_different_phone_numbers_are_different_customers() {
        // given
        var firstCustomerId = currentCustomerId(signInCustomer(uniquePhoneNumber()));

        // when
        var secondCustomerId = currentCustomerId(signInCustomer(uniquePhoneNumber()));

        // then
        assertThat(secondCustomerId).isNotEqualTo(firstCustomerId);
    }

    private UUID currentCustomerId(String accessToken) {
        return signedIn(accessToken)
                .get()
                .uri(CURRENT_CUSTOMER)
                .exchange()
                .expectStatus()
                .isOk()
                .returnResult(Identified.class)
                .getResponseBody()
                .id();
    }

    /** The id of a Customer. */
    private record Identified(UUID id) {}

    /** A sign-in response. */
    private record SignedIn(String accessToken, String tokenType, long expiresIn) {}
}
