package vn.phsms.shared;

/** {@code NOT_FOUND}: the resource does not exist or is not visible to the caller (BR-SEC-001, Q64). */
public final class NotFoundException extends DomainException {

    public NotFoundException() {
        super("NOT_FOUND", null, null);
    }
}
