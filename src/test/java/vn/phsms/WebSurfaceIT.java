package vn.phsms;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;

import vn.phsms.support.PostgresIT;

/** Public and management HTTP surface (SDS 01 §5, SDS 04 §1). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "management.server.port=0")
class WebSurfaceIT extends PostgresIT {

    private static final Path CONTRACT = Path.of("src/main/resources/openapi/openapi.yaml");
    private static final String API_PREFIX = "/api/v1";
    private static final Set<String> HTTP_METHODS = Set.of("get", "put", "post", "patch", "delete");

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int serverPort;

    @Value("${local.management.port}")
    int managementPort;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mappings;

    @Test
    void tc_api_005_healthOnlyOnManagementPort() throws Exception {
        for (String path : new String[] {"/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness"}) {
            HttpResponse<String> management = get(managementPort, path);
            assertThat(management.statusCode()).as(path).isEqualTo(200);
            assertThat(management.body()).as(path).contains("\"UP\"");
        }
        assertThat(get(serverPort, "/actuator/health").statusCode()).isEqualTo(404);
    }

    @Test
    @SuppressWarnings("unchecked")
    void tc_api_004_noEndpointOutsideTheContract() throws IOException {
        Set<String> contract = new TreeSet<>();
        try (Reader reader = Files.newBufferedReader(CONTRACT)) {
            Map<String, Object> doc = new Yaml().load(reader);
            Map<String, Map<String, Object>> paths = (Map<String, Map<String, Object>>) doc.get("paths");
            paths.forEach((path, operations) -> operations.keySet().stream()
                    .filter(HTTP_METHODS::contains)
                    .forEach(m -> contract.add(m.toUpperCase(Locale.ROOT) + " " + API_PREFIX + normalise(path))));
        }
        assertThat(contract).as("contract operations").isNotEmpty();

        Set<String> implemented = new TreeSet<>();
        mappings.getHandlerMethods().forEach((info, handler) -> {
            if (handler.getBeanType().getPackageName().startsWith("org.springframework")) {
                return; // framework error handling, not an API endpoint
            }
            info.getPatternValues().forEach(pattern -> info.getMethodsCondition().getMethods()
                    .forEach(method -> implemented.add(method.name() + " " + normalise(pattern))));
        });

        assertThat(implemented).as("endpoints not declared in %s", CONTRACT).isSubsetOf(contract);
    }

    private static String normalise(String path) {
        return path.replaceAll("\\{[^}]+}", "{}");
    }

    private HttpResponse<String> get(int port, String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
