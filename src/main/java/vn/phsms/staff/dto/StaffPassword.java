package vn.phsms.staff.dto;

/** The length a password an Admin sets for a staff member must have. */
final class StaffPassword {

    static final int MINIMUM_LENGTH = 8;
    static final int MAXIMUM_LENGTH = 128;

    private StaffPassword() {}
}
