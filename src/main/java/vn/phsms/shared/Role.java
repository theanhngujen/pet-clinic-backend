package vn.phsms.shared;

/** What an actor may do in the API. Access rules check the Spring Security authority of the role. */
public enum Role {
    ADMIN,
    VETERINARIAN,
    CUSTOMER_SERVICE_STAFF,
    CUSTOMER;

    /** The Spring Security authority of this role, such as {@code ROLE_ADMIN}, which {@code hasRole} checks. */
    public String authority() {
        return "ROLE_" + name();
    }
}
