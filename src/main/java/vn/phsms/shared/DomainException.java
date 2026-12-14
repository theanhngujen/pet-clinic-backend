package vn.phsms.shared;

import java.time.Duration;

/**
 * Base of the shared-kernel failures (SDS 05 §7.1). Each carries a stable code from the catalogue
 * (SDS 05 §7.2) and, where one applies, the SRS rule it enforces. It knows nothing about the transport:
 * the web adapter maps each subtype to its HTTP status (Q64).
 */
public abstract sealed class DomainException extends RuntimeException
        permits ConflictException, ForbiddenException, NotFoundException, RateLimitedException, RuleViolationException,
                UnauthenticatedException, ValidationException {

    private final String code;
    private final String ruleId;
    private final Duration retryAfter;

    protected DomainException(String code, String ruleId, Duration retryAfter) {
        super(code);
        this.code = code;
        this.ruleId = ruleId;
        this.retryAfter = retryAfter;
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
