package vn.phsms.shared;

import org.springframework.http.HttpStatus;

/**
 * A broken business rule. The {@link #code()} is the machine-readable error code, such as {@code slot-full}, that the
 * shared problem-details response carries so clients can show a localized message.
 */
public class DomainException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String code;
    private final HttpStatus status;

    public DomainException(String code, HttpStatus status, String message) {
        super(message);
        this.code = code;
        this.status = status;
    }

    /** A broken rule detected through a lower-level failure, which is kept as the cause. */
    public DomainException(String code, HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.status = status;
    }

    public String code() {
        return code;
    }

    public HttpStatus status() {
        return status;
    }
}
