package vn.phsms.shared;

/** 409: state, capacity or duplicate conflict (SDS 05 §7.1). */
public class ConflictException extends ApiException {

    public ConflictException(String code) {
        super(409, code, null, null);
    }
}
