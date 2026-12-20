package vn.phsms.shared.web;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.boot.http.converter.autoconfigure.ServerHttpMessageConvertersCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;
import tools.jackson.databind.ext.javatime.deser.LocalDateDeserializer;
import tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.type.LogicalType;

/**
 * Refuses a request body unless every value has the type of its field and every field is known: {@code -0.5} never
 * becomes a whole number, a phone number sent as a number never loses its leading zero, and a misspelled field is
 * reported instead of dropped. Dates and times are local ones in Asia/Ho_Chi_Minh, so one in UTC, ending in {@code Z},
 * is refused instead of losing its offset.
 *
 * <p>The application's own {@link JsonMapper} stays lenient, because it also reads the answers of external services,
 * which may add fields. For the same reason, a request body that an external service defines, such as a webhook, opts
 * out of the unknown-field rule with {@code @JsonIgnoreProperties(ignoreUnknown = true)}.
 */
@Configuration(proxyBeanMethods = false)
class StrictRequestBodies {

    /** Runs after Spring Boot's own customizers, so this JSON converter replaces theirs. */
    @Bean
    ServerHttpMessageConvertersCustomizer strictRequestBodyConverter(JsonMapper jsonMapper) {
        var strictDates = new SimpleModule("strict-dates")
                .addDeserializer(LocalDate.class, new LocalDateDeserializer(StrictDates.DATE))
                .addDeserializer(LocalDateTime.class, new LocalDateTimeDeserializer(StrictDates.DATE_TIME));
        var strictMapper = jsonMapper
                .rebuild()
                .addModule(strictDates)
                .defaultLeniency(false)
                .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
                .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .withCoercionConfig(
                        LogicalType.Textual,
                        text -> text.setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                                .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail))
                .build();
        return converters -> converters.withJsonConverter(new JacksonJsonHttpMessageConverter(strictMapper));
    }
}
