package vn.phsms.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import vn.phsms.support.ApiTest;

class SignInStaffTest extends ApiTest {

    @Test
    void staff_member_with_correct_credentials_receives_an_access_token() {
        // given
        var username = FIRST_ADMIN_USERNAME;
        var password = FIRST_ADMIN_PASSWORD;

        // when
        var response = requestSignIn(api, username, password);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.tokenType")
                .isEqualTo("Bearer")
                .jsonPath("$.expiresIn")
                .isEqualTo(900)
                .jsonPath("$.accessToken")
                .value(String.class, token -> assertThat(token).isNotBlank());
    }

    @Test
    void wrong_password_is_rejected_with_invalid_credentials() {
        // given
        var username = FIRST_ADMIN_USERNAME;
        var password = "not-the-password";

        // when
        var response = requestSignIn(api, username, password);

        // then
        response.expectStatus()
                .isUnauthorized()
                .expectHeader()
                .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("invalid-credentials");
    }

    @Test
    void unknown_username_is_rejected_with_the_same_invalid_credentials_error() {
        // given
        var username = "nobody";
        var password = FIRST_ADMIN_PASSWORD;

        // when
        var response = requestSignIn(api, username, password);

        // then
        response.expectStatus()
                .isUnauthorized()
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("invalid-credentials")
                .jsonPath("$.detail")
                .isEqualTo("The username or password is incorrect");
    }

    @Test
    void username_longer_than_64_characters_is_refused() {
        // given
        var username = "a".repeat(65);

        // when
        var response = requestSignIn(api, username, FIRST_ADMIN_PASSWORD);

        // then
        expectInvalid(response, "username");
    }

    @Test
    void username_is_matched_without_regard_to_case_or_surrounding_spaces() {
        // given
        var username = "  First-ADMIN ";
        var password = FIRST_ADMIN_PASSWORD;

        // when
        var response = requestSignIn(api, username, password);

        // then
        response.expectStatus().isOk();
    }

    @Test
    void sign_in_response_never_contains_the_password_or_its_hash() {
        // given
        var username = FIRST_ADMIN_USERNAME;
        var password = FIRST_ADMIN_PASSWORD;

        // when
        var response = requestSignIn(api, username, password);

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.password")
                .doesNotExist()
                .jsonPath("$.passwordHash")
                .doesNotExist()
                .consumeWith(result -> assertThat(new String(result.getResponseBodyContent(), StandardCharsets.UTF_8))
                        .doesNotContain(FIRST_ADMIN_PASSWORD)
                        .doesNotContain("$2a$"));
    }
}
