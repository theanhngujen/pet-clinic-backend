package vn.phsms.shared.openapi;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import vn.phsms.shared.openapi.ErrorCodes.ErrorCode;

/** How the shared problem-details response that {@code ProblemDetailsAdvice} writes is documented. */
final class ProblemSchema {

    static final String NAME = "ProblemResponse";

    private static final String WITH_FIELD_ERRORS = "validation-failed";

    private ProblemSchema() {}

    static Schema<?> schema() {
        var fieldError = new ObjectSchema();
        fieldError.addProperty("field", new StringSchema());
        fieldError.addProperty("message", new StringSchema());
        fieldError.setRequired(List.of("field", "message"));
        var problem = new ObjectSchema();
        problem.addProperty("title", new StringSchema());
        problem.addProperty("status", new IntegerSchema());
        problem.addProperty("detail", new StringSchema());
        problem.addProperty("instance", new StringSchema().format("uri-reference"));
        problem.addProperty("code", new StringSchema());
        problem.addProperty("timestamp", new StringSchema().format("date-time"));
        problem.addProperty("errors", new ArraySchema().items(fieldError));
        // Only validation-failed names errors, and what never reached a controller may lack the other two.
        problem.setRequired(List.of("title", "status", "code", "timestamp"));
        return problem;
    }

    /** The body of a response with this code, with an example. */
    static Content contentWith(ErrorCode code) {
        return new Content()
                .addMediaType(
                        org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        new MediaType()
                                .schema(new Schema<>().$ref(Components.COMPONENTS_SCHEMAS_REF + NAME))
                                .example(exampleOf(code)));
    }

    private static Map<String, Object> exampleOf(ErrorCode code) {
        var example = new LinkedHashMap<String, Object>();
        example.put("title", code.status().getReasonPhrase());
        example.put("status", code.status().value());
        example.put("detail", code.meaning());
        example.put("code", code.name());
        example.put("timestamp", "2026-12-20T02:00:00Z");
        if (code.name().equals(WITH_FIELD_ERRORS)) {
            example.put("errors", List.of(Map.of("field", "name", "message", "must not be blank")));
        }
        return example;
    }
}
