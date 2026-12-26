package vn.phsms.shared.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import java.time.LocalDateTime;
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
                .info(new Info()
                        .title("PHSMS API")
                        .version("v1")
                        .description("REST API of the Pet Health System, shared by the staff web app and the"
                                + " Customer mobile app."));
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

    private static String nameOf(HandlerMethod handlerMethod) {
        var controller = handlerMethod.getBeanType().getSimpleName().replaceFirst("Controller$", "");
        return StringUtils.uncapitalize(controller)
                + StringUtils.capitalize(handlerMethod.getMethod().getName());
    }
}
