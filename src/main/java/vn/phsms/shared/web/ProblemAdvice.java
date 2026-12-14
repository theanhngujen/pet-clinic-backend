package vn.phsms.shared.web;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import vn.phsms.shared.ConflictException;
import vn.phsms.shared.DomainException;
import vn.phsms.shared.ForbiddenException;
import vn.phsms.shared.NotFoundException;
import vn.phsms.shared.RateLimitedException;
import vn.phsms.shared.RuleViolationException;
import vn.phsms.shared.UnauthenticatedException;
import vn.phsms.shared.ValidationException;

/** Maps every failure to a problem response with a stable code (SDS 05 §7.1). */
@RestControllerAdvice
class ProblemAdvice extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ProblemAdvice.class);
    private static final Map<Integer, String> FRAMEWORK_CODES = Map.of(
            400, "VALIDATION_FAILED",
            404, "NOT_FOUND",
            405, "METHOD_NOT_ALLOWED",
            406, "NOT_ACCEPTABLE",
            413, "PAYLOAD_TOO_LARGE",
            415, "UNSUPPORTED_MEDIA_TYPE");

    private final Problems problems;

    ProblemAdvice(Problems problems) {
        this.problems = problems;
    }

    @ExceptionHandler(DomainException.class)
    ResponseEntity<ProblemDetail> handle(DomainException e) {
        if (e instanceof RateLimitedException) {
            log.warn("Rate limit refused a request: {}", e.code());
        }
        HttpHeaders headers = new HttpHeaders();
        if (e.retryAfter() != null) {
            headers.set(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, e.retryAfter().toSeconds())));
        }
        return response(problems.build(status(e), e.code(), e.ruleId(), null), headers);
    }

    /** The HTTP status of each domain failure (Q64). */
    static int status(DomainException e) {
        return switch (e) {
            case ValidationException v -> 400;
            case UnauthenticatedException u -> 401;
            case ForbiddenException f -> 403;
            case NotFoundException n -> 404;
            case ConflictException c -> 409;
            case RuleViolationException r -> 422;
            case RateLimitedException r -> 429;
        };
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> unexpected(Exception e) {
        log.error("Unhandled exception", e);
        return response(problems.build(500, "INTERNAL_ERROR", null, null), new HttpHeaders());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        List<Map<String, String>> errors = e.getBindingResult().getFieldErrors().stream()
                .map(f -> Map.of("field", "/" + f.getField().replace('.', '/'),
                        "code", f.getCode() == null ? "INVALID" : f.getCode()))
                .toList();
        return new ResponseEntity<>(problems.build(400, "VALIDATION_FAILED", null, errors), contentType(headers), status);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException e, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        if (causedByOversizeBody(e)) {
            return new ResponseEntity<>(problems.build(413, "PAYLOAD_TOO_LARGE", null, null), contentType(headers),
                    HttpStatusCode.valueOf(413));
        }
        return new ResponseEntity<>(problems.build(400, "VALIDATION_FAILED", null, null), contentType(headers), status);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
                                                             HttpStatusCode status, WebRequest request) {
        String code = FRAMEWORK_CODES.getOrDefault(status.value(), status.is5xxServerError() ? "INTERNAL_ERROR" : "VALIDATION_FAILED");
        return new ResponseEntity<>(problems.build(status.value(), code, null, null), contentType(headers), status);
    }

    private static boolean causedByOversizeBody(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof BodySizeLimitFilter.PayloadTooLargeException) {
                return true;
            }
        }
        return false;
    }

    private static HttpHeaders contentType(HttpHeaders headers) {
        HttpHeaders copy = new HttpHeaders();
        if (headers != null) {
            copy.putAll(headers);
        }
        copy.setContentType(Problems.PROBLEM_JSON);
        return copy;
    }

    private static ResponseEntity<ProblemDetail> response(ProblemDetail problem, HttpHeaders headers) {
        return ResponseEntity.status(problem.getStatus()).headers(contentType(headers)).body(problem);
    }
}
