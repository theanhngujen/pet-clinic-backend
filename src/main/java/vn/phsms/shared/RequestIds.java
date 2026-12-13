package vn.phsms.shared;

import java.util.Optional;

import org.slf4j.MDC;

/**
 * The request ID of the current unit of work (NFR-OBS-01). The web adapter sets it per request; jobs and
 * other non-request work have none.
 */
public final class RequestIds {

    /** Log-context key that holds the request ID. */
    public static final String MDC_KEY = "requestId";

    private RequestIds() {
    }

    public static Optional<String> current() {
        return Optional.ofNullable(MDC.get(MDC_KEY));
    }
}
