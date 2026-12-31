package vn.phsms.shared.openapi;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;

/**
 * What the error codes of the API mean, from {@code openapi/error-codes.txt}, and which of them each endpoint answers,
 * from {@code openapi/endpoint-refusals.txt}.
 */
final class ErrorCodes {

    private final Map<String, ErrorCode> byName;
    private final Map<String, List<String>> namesByEndpoint;

    private ErrorCodes(Map<String, ErrorCode> byName, Map<String, List<String>> namesByEndpoint) {
        this.byName = byName;
        this.namesByEndpoint = namesByEndpoint;
    }

    static ErrorCodes read() {
        return new ErrorCodes(
                linesOf("openapi/error-codes.txt")
                        .map(line -> line.split(" +", 3))
                        .map(parts -> new ErrorCode(parts[0], HttpStatus.valueOf(Integer.parseInt(parts[1])), parts[2]))
                        .collect(Collectors.toMap(ErrorCode::name, Function.identity())),
                linesOf("openapi/endpoint-refusals.txt")
                        .map(line -> line.split(" +", 3))
                        .collect(Collectors.groupingBy(
                                parts -> endpoint(parts[0], parts[1]),
                                Collectors.mapping(parts -> parts[2], Collectors.toList()))));
    }

    /** The names of the codes listed for this endpoint. Those that any endpoint may answer are not among them. */
    Collection<String> listedFor(String httpMethod, String path) {
        return namesByEndpoint.getOrDefault(endpoint(httpMethod, path), List.of());
    }

    ErrorCode get(String name) {
        var code = byName.get(name);
        if (code == null) {
            throw new IllegalArgumentException("openapi/error-codes.txt does not describe " + name);
        }
        return code;
    }

    private static String endpoint(String httpMethod, String path) {
        return httpMethod + " " + path;
    }

    private static Stream<String> linesOf(String resource) {
        try {
            return new ClassPathResource(resource)
                    .getContentAsString(StandardCharsets.UTF_8)
                    .lines();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The {@code code} of a problem, the status it is always answered with, and what it means. */
    record ErrorCode(String name, HttpStatus status, String meaning) {}
}
