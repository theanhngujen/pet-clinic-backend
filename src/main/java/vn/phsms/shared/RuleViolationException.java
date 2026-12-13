package vn.phsms.shared;

/** A business rule refused the command; {@code ruleId} names the SRS rule when there is one (SDS 05 §7.1). */
public final class RuleViolationException extends DomainException {

    public RuleViolationException(String code, String ruleId) {
        super(code, ruleId, null);
    }
}
