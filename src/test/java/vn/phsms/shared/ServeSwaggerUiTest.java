package vn.phsms.shared;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.phsms.support.ApiTest;

class ServeSwaggerUiTest extends ApiTest {

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/swagger-ui/index.html",
                "/swagger-ui/swagger-ui-bundle.js",
                "/swagger-ui/swagger-initializer.js",
                "/v3/api-docs/swagger-config"
            })
    void swagger_ui_is_served_without_a_token(String path) {
        // when
        var response = api.get().uri(path).exchange();

        // then
        response.expectStatus().isOk();
    }

    @Test
    void openapi_document_asks_for_a_bearer_token() {
        // when
        var response = api.get().uri("/v3/api-docs").exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.components.securitySchemes.bearerAuth.scheme")
                .isEqualTo("bearer")
                .jsonPath("$.security[0].bearerAuth")
                .exists();
    }

    /** Swagger UI would otherwise send an expired token along and be refused before the sign-in is read. */
    @ParameterizedTest
    @ValueSource(strings = {"staff", "customers"})
    void sign_in_is_documented_as_needing_no_token(String who) {
        // when
        var response = api.get().uri("/v3/api-docs").exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.paths['/api/v1/auth/" + who + "/sign-in'].post.security")
                .isEmpty();
    }
}
