package vn.phsms.shared.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Clock;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Replaces Spring Boot's {@code /error} endpoint so that errors raised outside Spring MVC, such as a request the
 * security firewall rejects or a failing servlet filter, still get the shared problem-details response with a
 * {@code code}. It never shows the error's message, which may hold internal details.
 */
@Controller
class ProblemDetailsErrorController implements ErrorController {

    private static final Logger log = LoggerFactory.getLogger(ProblemDetailsErrorController.class);

    private final Clock clock;

    ProblemDetailsErrorController(Clock clock) {
        this.clock = clock;
    }

    @RequestMapping("${server.error.path:${error.path:/error}}")
    ResponseEntity<ProblemDetail> error(HttpServletRequest request) {
        var status = statusOf(request);
        var problem = ProblemDetail.forStatus(status);
        problem.setProperty("code", ProblemCodes.forStatus(status));
        problem.setProperty("timestamp", clock.instant());
        if (request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI) instanceof String uri) {
            problem.setInstance(parsedOrNull(uri));
        }
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    private static HttpStatus statusOf(HttpServletRequest request) {
        if (request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer code) {
            var status = HttpStatus.resolve(code);
            if (status != null) {
                return status;
            }
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }

    /** The request's path, or null to leave {@code instance} out when the path is not even a valid URI. */
    private static @Nullable URI parsedOrNull(String uri) {
        try {
            return URI.create(uri);
        } catch (IllegalArgumentException e) {
            log.debug("The rejected request's path is not a valid URI, so the problem has no instance", e);
            return null;
        }
    }
}
