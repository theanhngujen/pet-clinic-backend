package vn.phsms.shared.openapi;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.time.LocalDateTime;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;

/** Describes the API in the OpenAPI document served at {@code /v3/api-docs}. */
@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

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
                .info(new Info().title("PHSMS API").version("v1"))
                .components(new Components()
                        .addSchemas(ProblemSchema.NAME, ProblemSchema.schema())
                        .addSecuritySchemes(
                                DocumentedResponses.ACCESS_TOKEN,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }

    /**
     * Names each operation after its controller and method, such as {@code customerCreate}. By default springdoc takes
     * the method alone and numbers equal names, so a new endpoint would rename others in the generated clients.
     */
    @Bean
    OperationCustomizer operationNames() {
        return (operation, handlerMethod) -> operation.operationId(nameOf(handlerMethod));
    }

    /**
     * Groups the operations by the first part of their path below {@code /api/v1}, so {@code auth} holds everything
     * under {@code /api/v1/auth}. Swagger UI shows each group as a section that opens and closes.
     */
    @Bean
    OpenApiCustomizer operationGroups() {
        return openApi -> openApi.getPaths()
                .forEach((path, operations) ->
                        operations.readOperations().forEach(operation -> operation.setTags(List.of(groupOf(path)))));
    }

    /** Leaves out the description springdoc gives the server, which says only that it generated the URL. */
    @Bean
    OpenApiCustomizer serversWithoutDescription() {
        return openApi -> openApi.getServers().forEach(server -> server.setDescription(null));
    }

    /**
     * Lists null among the values of an enum that may be null. Springdoc documents only its type as one that may be
     * null, so the list of values would still refuse it, and the generated clients with it.
     */
    @Bean
    OpenApiCustomizer nullAmongEnumValues() {
        return openApi -> {
            for (Schema<?> schema : openApi.getComponents().getSchemas().values()) {
                if (schema.getProperties() != null) {
                    schema.getProperties().values().forEach(OpenApiConfiguration::addNullToValues);
                }
            }
        };
    }

    private static void addNullToValues(Schema<?> field) {
        var values = field.getEnum();
        var types = field.getTypes();
        if (values != null && types != null && types.contains("null") && !values.contains(null)) {
            field.addEnumItemObject(null);
        }
    }

    private static String groupOf(String path) {
        return path.replaceFirst("^/api/v1/([^/]+).*", "$1");
    }

    private static String nameOf(HandlerMethod handlerMethod) {
        return StringUtils.uncapitalize(controllerOf(handlerMethod))
                + StringUtils.capitalize(handlerMethod.getMethod().getName());
    }

    private static String controllerOf(HandlerMethod handlerMethod) {
        return handlerMethod.getBeanType().getSimpleName().replaceFirst("Controller$", "");
    }
}
