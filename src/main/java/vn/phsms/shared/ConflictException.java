package vn.phsms.shared;

/** State, capacity or duplicate conflict (SDS 05 §7.1). */
public final class ConflictException extends DomainException {

    public ConflictException(String code) {
        super(code, null, null);
    }
}
