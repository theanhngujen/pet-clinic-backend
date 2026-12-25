package vn.phsms.shared.web;

import java.net.URI;
import java.sql.SQLException;
import java.time.Clock;
import java.util.List;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.hibernate.exception.ConstraintViolationException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.DomainException;

/**
 * The one place that turns exceptions into the shared problem-details response. Every response carries a
 * machine-readable {@code code} that clients map to a localized message: a {@link DomainException}'s own code, or a
 * generic code for failures of the HTTP layer.
 */
@RestControllerAdvice
class ProblemDetailsAdvice extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ProblemDetailsAdvice.class);

    private final Clock clock;

    ProblemDetailsAdvice(Clock clock) {
        this.clock = clock;
    }

    /**
     * A server error, such as an external service that does not answer, is logged with its cause: the client is only
     * told to try again, which never helps when our settings are wrong.
     */
    @ExceptionHandler(DomainException.class)
    ResponseEntity<ProblemDetail> handleDomainException(DomainException ex, WebRequest request) {
        if (ex.status().is5xxServerError()) {
            log.error("A request failed with {}", ex.code(), ex);
        }
        return respond(ProblemDetail.forStatusAndDetail(ex.status(), ex.getMessage()), ex.code(), request);
    }

    /** Two saves of the same version raced and this one lost: the client should read the record again and retry. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> handleConcurrentModification(
            OptimisticLockingFailureException ex, WebRequest request) {
        return handleDomainException(new ConcurrentModificationException(), request);
    }

    /** Also reached from the security filter chain, whose entry point hands its exceptions to this advice. */
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> handleUnauthenticated(AuthenticationException ex, WebRequest request) {
        var problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED, "A valid access token is required to access this resource");
        return respond(problem, ProblemCodes.forStatus(HttpStatus.UNAUTHORIZED), request);
    }

    /** Also reached from the security filter chain, whose access-denied handler hands its exceptions to this advice. */
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        var problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "Your role does not allow access to this resource");
        return respond(problem, ProblemCodes.forStatus(HttpStatus.FORBIDDEN), request);
    }

    /**
     * Tomcat cannot read the parameters, such as one that ends in {@code %zz} (400) or a form that is too large (413).
     * Its message may quote a value, such as a phone number, so it is neither logged nor shown.
     */
    @ExceptionHandler(InvalidParameterException.class)
    ResponseEntity<ProblemDetail> handleUnreadableParameter(InvalidParameterException ex, WebRequest request) {
        var status = HttpStatusCode.valueOf(ex.getErrorCode());
        var problem = ProblemDetail.forStatusAndDetail(status, "The parameters of the request cannot be read");
        return respond(problem, ProblemCodes.forStatus(status), request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, WebRequest request) {
        logUnexpected(ex);
        var problem =
                ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
        return respond(problem, "internal-error", request);
    }

    /**
     * PostgreSQL quotes the values that broke a constraint, such as a phone number, in its error messages. A database
     * error is therefore logged by its SQLState and constraint name, with the stack traces of its chain but none of
     * their messages.
     */
    private static void logUnexpected(Exception ex) {
        var sqlError = causeOfType(ex, SQLException.class);
        if (sqlError == null) {
            log.error("Unexpected error", ex);
            return;
        }
        var violation = causeOfType(ex, ConstraintViolationException.class);
        log.error(
                "Unexpected database error with SQLState {} on constraint {}",
                sqlError.getSQLState(),
                violation == null ? null : violation.getConstraintName(),
                withoutMessages(ex));
    }

    private static <T extends Throwable> @Nullable T causeOfType(Throwable ex, Class<T> type) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause() == cause ? null : cause.getCause()) {
            if (type.isInstance(cause)) {
                return type.cast(cause);
            }
        }
        return null;
    }

    private static RedactedException withoutMessages(Throwable ex) {
        var cause = ex.getCause();
        var redacted = new RedactedException(ex, cause == null || cause == ex ? null : withoutMessages(cause));
        redacted.setStackTrace(ex.getStackTrace());
        return redacted;
    }

    /** Stands in for one exception of a chain in the log: its type and stack trace, without its message. */
    private static final class RedactedException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        RedactedException(Throwable original, @Nullable RedactedException cause) {
            super(original.getClass().getName(), cause, false, true);
        }
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleExceptionInternal(
            Exception ex, @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        var response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (response != null && response.getBody() instanceof ProblemDetail problem) {
            if (ex instanceof BindingResult bindingResult) {
                problem.setProperty("errors", fieldErrors(bindingResult));
            }
            complete(problem, codeFor(ex, statusCode), request);
        }
        return response;
    }

    private ResponseEntity<ProblemDetail> respond(ProblemDetail problem, String code, WebRequest request) {
        complete(problem, code, request);
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }

    private void complete(ProblemDetail problem, String code, WebRequest request) {
        problem.setProperty("code", code);
        problem.setProperty("timestamp", clock.instant());
        if (problem.getInstance() == null && request instanceof ServletWebRequest servletRequest) {
            problem.setInstance(URI.create(servletRequest.getRequest().getRequestURI()));
        }
    }

    private static String codeFor(Exception ex, HttpStatusCode statusCode) {
        if (ex instanceof BindingResult) {
            return "validation-failed";
        }
        if (ex instanceof HttpMessageNotReadableException) {
            return "malformed-request";
        }
        return ProblemCodes.forStatus(statusCode);
    }

    private static List<FieldViolation> fieldErrors(BindingResult bindingResult) {
        return bindingResult.getFieldErrors().stream()
                .map(error -> new FieldViolation(error.getField(), String.valueOf(error.getDefaultMessage())))
                .toList();
    }

    /** One invalid field of a request, in the {@code errors} property of a validation-failed problem. */
    record FieldViolation(String field, String message) {}
}
