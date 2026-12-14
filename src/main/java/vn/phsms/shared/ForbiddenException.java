package vn.phsms.shared;

/** Authenticated but not allowed: {@code FORBIDDEN}, {@code STEP_UP_REQUIRED}, {@code TWO_FACTOR_ENROLMENT_REQUIRED} (SDS 05 §7.2). */
public final class ForbiddenException extends DomainException {

    public ForbiddenException(String code, String ruleId) {
        super(code, ruleId, null);
    }
}
