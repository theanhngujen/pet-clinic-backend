package vn.phsms.shared;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * A constraint or unique index of the database, by its name in the migrations. A service compares the violation a
 * flush raised with the one it expects when two requests race, and throws its domain exception only for that one.
 */
public record DatabaseConstraint(String name) {

    public boolean isViolatedBy(DataIntegrityViolationException exception) {
        return exception.getCause() instanceof ConstraintViolationException violation
                && name.equals(violation.getConstraintName());
    }
}
