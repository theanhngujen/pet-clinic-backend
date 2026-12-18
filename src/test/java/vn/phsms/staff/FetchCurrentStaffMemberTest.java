package vn.phsms.staff;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import vn.phsms.support.ApiTest;

class FetchCurrentStaffMemberTest extends ApiTest {

    private static final String CURRENT_STAFF_MEMBER = "/api/v1/staff/me";

    @Test
    void signed_in_admin_fetches_themselves_with_role_and_no_clinic() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = admin.get().uri(CURRENT_STAFF_MEMBER).exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.id")
                .isNotEmpty()
                .jsonPath("$.username")
                .isEqualTo(FIRST_ADMIN_USERNAME)
                .jsonPath("$.role")
                .isEqualTo("ADMIN")
                .jsonPath("$.clinicId")
                .isEmpty();
    }

    @Test
    void current_staff_member_never_contains_the_password_or_its_hash() {
        // given
        var admin = asFirstAdmin();

        // when
        var response = admin.get().uri(CURRENT_STAFF_MEMBER).exchange();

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
