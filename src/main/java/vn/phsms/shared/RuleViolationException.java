package vn.phsms.shared;

/** 422: a business rule refused the command; {@code ruleId} names the SRS rule when there is one (SDS 05 §7.1). */
public class RuleViolationException extends ApiException {

    public RuleViolationException(String code, String ruleId) {
        super(422, code, ruleId, null);
    }
}
