package vn.phsms.customers.entity;

/**
 * Whether a Pet is still served. A deceased Pet or one its Customer no longer owns stays on record for its history but
 * leaves the lists of active Pets, which booking and reminders use.
 */
public enum PetStatus {
    ACTIVE,
    DECEASED,
    NO_LONGER_OWNED
}
