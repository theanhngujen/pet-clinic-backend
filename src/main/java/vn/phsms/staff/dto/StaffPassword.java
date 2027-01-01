package vn.phsms.staff.dto;

/** The length a new password of a staff member must have, whoever sets it. */
public final class StaffPassword {

    public static final int MINIMUM_LENGTH = 8;
    public static final int MAXIMUM_LENGTH = 128;

    private StaffPassword() {}
}
