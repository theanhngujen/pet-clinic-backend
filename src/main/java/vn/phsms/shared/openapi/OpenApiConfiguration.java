package vn.phsms.shared.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Describes the API in the OpenAPI document served at {@code /v3/api-docs}. */
@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

    @Bean
    OpenAPI phsmsOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("PHSMS API")
                        .version("v1")
                        .description("REST API of the Pet Health System, shared by the staff web app and the"
                                + " Customer mobile app."));
    }
}
