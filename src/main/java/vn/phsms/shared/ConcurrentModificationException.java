package vn.phsms.shared;

import org.springframework.http.HttpStatus;

/**
 * A change based on a version of a record that is no longer the stored one: someone else changed it first. The client
 * should read the record again and retry. Answered with the {@code concurrent-modification} code.
 */
public class ConcurrentModificationException extends DomainException {

    private static final long serialVersionUID = 1L;

    public ConcurrentModificationException() {
        super(
                "concurrent-modification",
                HttpStatus.CONFLICT,
                "The record was changed by someone else; read it again and retry");
    }
}
