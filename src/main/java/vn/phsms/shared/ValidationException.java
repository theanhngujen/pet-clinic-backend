package vn.phsms.shared;

/** 400 {@code VALIDATION_FAILED}: input the contract schema cannot express (SDS 05 §7.1). */
public class ValidationException extends ApiException {

    public ValidationException() {
        super(400, "VALIDATION_FAILED", null, null);
    }
}
