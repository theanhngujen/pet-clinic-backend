package vn.phsms.shared.openapi;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.time.LocalDateTime;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Describes the API in the OpenAPI document served at {@code /v3/api-docs}. */
@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

    private static final String BEARER_AUTH = "bearerAuth";

    static {
        // By default a LocalDateTime is documented as date-time, which has an offset; the API refuses one.
        SpringDocUtils.getConfig()
                .replaceWithSchema(
                        LocalDateTime.class,
                        new StringSchema().format("date-time-local").example("2026-12-20T09:00"));
    }

    @Bean
    OpenAPI phsmsOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("PHSMS API")
                        .version("v1")
                        .description("REST API of the Pet Health System, shared by the staff web app and the"
                                + " Customer mobile app."))
                .components(new Components()
                        .addSecuritySchemes(
                                BEARER_AUTH,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("The access token a sign-in answers.")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }
}
