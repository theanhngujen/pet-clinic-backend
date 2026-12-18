package vn.phsms.shared.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/** The generic {@code code} of a problem that no more specific rule names, chosen from its HTTP status. */
final class ProblemCodes {

    private ProblemCodes() {}

    static String forStatus(HttpStatusCode statusCode) {
        var status = HttpStatus.resolve(statusCode.value());
        if (status == null) {
            return "error";
        }
        return switch (status) {
            case BAD_REQUEST -> "invalid-request";
            case UNAUTHORIZED -> "unauthenticated";
            case FORBIDDEN -> "access-denied";
            case NOT_FOUND -> "not-found";
            case METHOD_NOT_ALLOWED -> "method-not-allowed";
            case NOT_ACCEPTABLE -> "not-acceptable";
            case CONTENT_TOO_LARGE -> "content-too-large";
            case UNSUPPORTED_MEDIA_TYPE -> "unsupported-media-type";
            case SERVICE_UNAVAILABLE -> "service-unavailable";
            default -> status.is5xxServerError() ? "internal-error" : "error";
        };
    }
}
