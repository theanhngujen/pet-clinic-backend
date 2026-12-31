package vn.phsms.support;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * Notes every refusal an endpoint answers in a test but openapi/endpoint-refusals.txt does not list, however the test
 * checks it, so that {@link ApiTest} fails that test. It exists only on the test classpath.
 */
@RestControllerAdvice
class UnlistedRefusals implements ResponseBodyAdvice<Object> {

    static final Path LISTED_REFUSALS = Path.of("src", "main", "resources", "openapi", "endpoint-refusals.txt");

    /** What the documentation says of each code: its name, its status and what it means. */
    private static final Path DESCRIBED_CODES = Path.of("src", "main", "resources", "openapi", "error-codes.txt");

    /** Codes the file leaves out, since any endpoint, or any that changes a record, may answer them. */
    private static final Set<String> CODES_OF_ANY_ENDPOINT = Set.of(
            "access-denied",
            "concurrent-modification",
            "content-too-large",
            "error",
            "internal-error",
            "invalid-request",
            "malformed-request",
            "method-not-allowed",
            "not-acceptable",
            "not-found",
            "service-unavailable",
            "unauthenticated",
            "unsupported-media-type",
            "validation-failed");

    private final Set<String> listed;
    private final Set<String> unlisted = ConcurrentHashMap.newKeySet();
    private final Map<String, String> describedStatuses;

    UnlistedRefusals() throws IOException {
        this.listed = Set.copyOf(Files.readAllLines(LISTED_REFUSALS));
        this.describedStatuses = Files.readAllLines(DESCRIBED_CODES).stream()
                .map(line -> line.split(" +", 3))
                .collect(Collectors.toMap(parts -> parts[0], parts -> parts[1]));
    }

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    /** Called before the client gets the response, so the refusal is noted when the test goes on. */
    @Override
    public @Nullable Object beforeBodyWrite(
            @Nullable Object body,
            MethodParameter returnType,
            MediaType selectedContentType,
            Class<? extends HttpMessageConverter<?>> selectedConverterType,
            ServerHttpRequest request,
            ServerHttpResponse response) {
        if (body instanceof ProblemDetail problem && request instanceof ServletServerHttpRequest servletRequest) {
            var path = servletRequest.getServletRequest().getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            var code = String.valueOf(problem.getProperties().get("code"));
            if (path != null && path.toString().startsWith("/api/") && !CODES_OF_ANY_ENDPOINT.contains(code)) {
                var line = "%-6s %-72s %s".formatted(request.getMethod(), path, code);
                if (!listed.contains(line)) {
                    unlisted.add(line);
                }
                var status = String.valueOf(problem.getStatus());
                if (!status.equals(describedStatuses.getOrDefault(code, status))) {
                    unlisted.add("%s is answered with %s, but %s describes it with %s"
                            .formatted(code, status, DESCRIBED_CODES, describedStatuses.get(code)));
                }
            }
        }
        return body;
    }

    /** The lines the file lacks for the refusals since the last call, and the codes described with another status. */
    List<String> take() {
        var lines = List.copyOf(new TreeSet<>(unlisted));
        unlisted.clear();
        return lines;
    }
}
