package vn.phsms.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import vn.phsms.support.ApiTest;

class ServeApiDocumentationTest extends ApiTest {

    @Test
    void running_api_serves_its_openapi_documentation() {
        // given
        var documentationPath = "/v3/api-docs";

        // when
        var response = api.get().uri(documentationPath).exchange();

        // then
        response.expectStatus()
                .isOk()
                .expectHeader()
                .contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
                .expectBody()
                .jsonPath("$.openapi")
                .value(String.class, version -> assertThat(version).startsWith("3."))
                .jsonPath("$.info.title")
                .isEqualTo("PHSMS API");
    }
}
