package vn.phsms.shared;

import java.io.Serial;
import java.io.Serializable;
import java.util.UUID;

/**
 * Who is making the current request: a staff member's or Customer Account's id, and their role. Read it through
 * {@link CurrentActor}.
 */
public record Actor(UUID id, Role role) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
