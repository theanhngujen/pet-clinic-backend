package vn.phsms.shared.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.StringSchema;
import java.time.LocalDateTime;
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

    private static String nameOf(HandlerMethod handlerMethod) {
        var controller = handlerMethod.getBeanType().getSimpleName().replaceFirst("Controller$", "");
        return StringUtils.uncapitalize(controller)
                + StringUtils.capitalize(handlerMethod.getMethod().getName());
    }
}
