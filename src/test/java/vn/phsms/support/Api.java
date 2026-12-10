package vn.phsms.support;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Minimal HTTP client for the public API under {@code /api/v1}. */
public final class Api {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final AtomicInteger CLIENTS = new AtomicInteger();
    private final HttpClient http = HttpClient.newHttpClient();
    private final String base;
    private final String clientIp;

    /**
     * Each instance is one client address, sent as {@code X-Forwarded-For} the way the reverse proxy does, so
     * per-IP rate limits (SDS 06 §9) apply per test and not to the whole suite.
     */
    public Api(int port) {
        this.base = "http://localhost:" + port + "/api/v1";
        int n = CLIENTS.incrementAndGet();
        // 198.18.0.0/15 is reserved for testing and is not a trusted-proxy range.
        this.clientIp = "198." + (18 + (n >> 16 & 1)) + "." + (n >> 8 & 0xFF) + "." + (n & 0xFF);
    }

    public Response post(String path, String jsonBody) {
        return send("POST", path, jsonBody, Map.of());
    }

    public Response send(String method, String path, String body, Map<String, String> headers) {
        Map<String, String> all = new LinkedHashMap<>();
        all.put("Content-Type", "application/json");
        all.put("Accept", "application/json, application/problem+json");
        all.put("X-Forwarded-For", clientIp);
        all.putAll(headers);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(base + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        all.forEach((k, v) -> {
            if (v != null) {
                builder.header(k, v);
            }
        });
        try {
            return new Response(http.send(builder.build(), HttpResponse.BodyHandlers.ofString()));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    public record Response(HttpResponse<String> raw) {
        public int status() {
            return raw.statusCode();
        }

        public String body() {
            return raw.body();
        }

        public String header(String name) {
            return raw.headers().firstValue(name).orElse(null);
        }

        public String contentType() {
            return header("Content-Type");
        }

        /** The whole {@code Set-Cookie} header for cookie {@code name}, or null. */
        public String setCookie(String name) {
            return raw.headers().allValues("Set-Cookie").stream()
                    .filter(c -> c.startsWith(name + "=")).findFirst().orElse(null);
        }

        /** The value the response sets for cookie {@code name}, or null. */
        public String cookieValue(String name) {
            String header = setCookie(name);
            return header == null ? null : header.substring(name.length() + 1).split(";", 2)[0];
        }

        public JsonNode json() {
            try {
                return JSON.readTree(raw.body());
            } catch (IOException e) {
                throw new AssertionError("Not JSON: " + raw.body(), e);
            }
        }

        public Response isProblem() {
            ContractValidator.contract().assertProblem(contentType(), body());
            return this;
        }

        /** Validates this response against the contract for {@code operationId}. */
        public Response conformsTo(String operationId) {
            ContractValidator.contract().assertResponse(operationId, status(), contentType(), body());
            return this;
        }
    }
}
