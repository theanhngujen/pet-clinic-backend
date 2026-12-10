package vn.phsms.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.yaml.snakeyaml.Yaml;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;

/**
 * Validates real responses against {@code openapi.yaml} (SDS 04 §1 "Conformance", TC-API-003).
 * The response schema of an operation and status is resolved from the contract itself, so a
 * response that drifts from the contract fails the test that produced it.
 */
public final class ContractValidator {

    public static final Path CONTRACT = Path.of("src/main/resources/openapi/openapi.yaml");

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ContractValidator INSTANCE = new ContractValidator();

    private final Map<String, Object> document;
    private final Map<String, Map<String, Object>> operations = new LinkedHashMap<>();

    @SuppressWarnings("unchecked")
    private ContractValidator() {
        try (Reader reader = Files.newBufferedReader(CONTRACT)) {
            document = new Yaml().load(reader);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        var paths = (Map<String, Map<String, Object>>) document.get("paths");
        paths.values().forEach(item -> item.values().forEach(op -> {
            if (op instanceof Map<?, ?> m && m.get("operationId") instanceof String id) {
                operations.put(id, (Map<String, Object>) m);
            }
        }));
    }

    public static ContractValidator contract() {
        return INSTANCE;
    }

    public Set<String> operationIds() {
        return operations.keySet();
    }

    /** Asserts that the operation declares {@code status} and that {@code body} matches its schema. */
    @SuppressWarnings("unchecked")
    public void assertResponse(String operationId, int status, String contentType, String body) {
        Map<String, Object> op = operations.get(operationId);
        assertThat(op).as("operation %s in contract", operationId).isNotNull();
        Map<String, Object> responses = (Map<String, Object>) op.get("responses");
        Object declared = responses.get(String.valueOf(status));
        assertThat(declared).as("%s declares status %s", operationId, status).isNotNull();
        Map<String, Object> response = resolve((Map<String, Object>) declared);
        Map<String, Object> content = (Map<String, Object>) response.get("content");
        if (content == null) {
            assertThat(body).as("%s %s has no body", operationId, status).isNullOrEmpty();
            return;
        }
        String mediaType = contentType == null ? null : contentType.split(";")[0].trim();
        assertThat(content).as("%s %s media type", operationId, status).containsKey(mediaType);
        Map<String, Object> schema = (Map<String, Object>) ((Map<String, Object>) content.get(mediaType)).get("schema");
        assertSchema(schema, body, operationId + " " + status);
    }

    /** Asserts a problem response that no single operation declares (405, 413, 415 …). */
    public void assertProblem(String contentType, String body) {
        assertThat(contentType).startsWith("application/problem+json");
        assertSchema(Map.of("$ref", "#/components/schemas/Problem"), body, "Problem");
    }

    private void assertSchema(Map<String, Object> schema, String body, String label) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("$schema", "https://json-schema.org/draft/2020-12/schema");
        root.put("components", document.get("components"));
        root.putAll(schema);
        try {
            var validator = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
                    .getSchema(JSON.valueToTree(root));
            JsonNode node = JSON.readTree(body);
            Set<ValidationMessage> errors = validator.validate(node);
            assertThat(errors.stream().map(ValidationMessage::getMessage).collect(Collectors.toSet()))
                    .as("%s body matches contract: %s", label, body).isEmpty();
        } catch (IOException e) {
            throw new AssertionError("Body is not JSON: " + body, e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> resolve(Map<String, Object> node) {
        Object ref = node.get("$ref");
        if (!(ref instanceof String pointer)) {
            return node;
        }
        Object current = document;
        for (String part : pointer.substring(2).split("/")) {
            current = ((Map<String, Object>) current).get(part);
        }
        return resolve((Map<String, Object>) current);
    }
}
