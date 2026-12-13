package vn.phsms.shared;

/** {@code VALIDATION_FAILED}: input the contract schema cannot express (SDS 05 §7.1). */
public final class ValidationException extends DomainException {

    public ValidationException() {
        super("VALIDATION_FAILED", null, null);
    }
}
