package vn.phsms.shared.openapi;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Schema;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.stereotype.Component;

/**
 * Documents every field of a response as required, because a response carries all its fields, also those that are null.
 * What a request needs follows from its constraints, so a type that a request holds stays as it is, and so does a
 * problem, which has some of its fields only for some codes.
 */
@Component
class RequiredResponseFields implements OpenApiCustomizer {

    @Override
    public void customise(OpenAPI openApi) {
        var components = openApi.getComponents();
        var unchanged = new HashSet<>(Set.of(ProblemSchema.NAME));
        openApi.getPaths().values().stream()
                .map(PathItem::readOperations)
                .flatMap(List::stream)
                .flatMap(RequiredResponseFields::bodySchemas)
                .forEach(body -> addNames(body, components, unchanged));
        components.getSchemas().forEach((name, schema) -> {
            if (!unchanged.contains(name) && schema.getProperties() != null) {
                requireAllFields(schema);
            }
        });
    }

    private static Stream<Schema<?>> bodySchemas(Operation operation) {
        var body = operation.getRequestBody();
        if (body == null || body.getContent() == null) {
            return Stream.empty();
        }
        return body.getContent().values().stream().map(content -> content.getSchema());
    }

    private static void requireAllFields(Schema<?> schema) {
        schema.setRequired(new ArrayList<>(schema.getProperties().keySet()));
    }

    /** Adds the names of the types this schema holds, directly or inside one another. */
    private static void addNames(@Nullable Schema<?> schema, Components components, Set<String> names) {
        if (schema == null) {
            return;
        }
        if (schema.get$ref() != null) {
            var name = schema.get$ref().substring(Components.COMPONENTS_SCHEMAS_REF.length());
            if (names.add(name)) {
                addNames(components.getSchemas().get(name), components, names);
            }
        }
        partsOf(schema).forEach(part -> addNames(part, components, names));
    }

    private static Stream<@Nullable Schema<?>> partsOf(Schema<?> schema) {
        var parts = new ArrayList<@Nullable Schema<?>>();
        parts.add(schema.getItems());
        if (schema.getProperties() != null) {
            schema.getProperties().values().forEach(parts::add);
        }
        if (schema.getOneOf() != null) {
            schema.getOneOf().forEach(parts::add);
        }
        if (schema.getAdditionalProperties() instanceof Schema<?> values) {
            parts.add(values);
        }
        return parts.stream();
    }
}
