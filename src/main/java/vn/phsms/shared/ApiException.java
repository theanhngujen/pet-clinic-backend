package vn.phsms.shared;

import java.time.Duration;

/**
 * Base of the shared-kernel exceptions (SDS 05 §7.1). Each carries a stable code from the catalogue
 * (SDS 05 §7.2); title and detail are localized from the {@code problems} bundle by code (NFR-LOC-01).
 */
public abstract class ApiException extends RuntimeException {

    private final int status;
    private final String code;
    private final String ruleId;
    private final Duration retryAfter;

    protected ApiException(int status, String code, String ruleId, Duration retryAfter) {
        super(code);
        this.status = status;
        this.code = code;
        this.ruleId = ruleId;
        this.retryAfter = retryAfter;
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }

    public String ruleId() {
        return ruleId;
    }

    public Duration retryAfter() {
        return retryAfter;
    }
}
