package vn.phsms.staff;

import java.util.UUID;
import vn.phsms.shared.Role;

/** A staff member whose username and password were just checked. */
public record AuthenticatedStaff(UUID id, Role role) {}
