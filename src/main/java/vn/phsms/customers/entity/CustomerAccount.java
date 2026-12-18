package vn.phsms.customers.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A Customer's login to the mobile app, attached to the Customer whose phone number Firebase verified. A Customer has
 * at most one, and it never moves to another Customer.
 */
@Entity
@Table(schema = "customers", name = "customer_account")
public class CustomerAccount {

    @Id
    private UUID id;

    private UUID customerId;

    private Instant createdAt;

    protected CustomerAccount() {
        // For JPA.
    }

    private CustomerAccount(UUID customerId, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.customerId = customerId;
        this.createdAt = createdAt;
    }

    /** The Customer Account of this Customer, opened when they first sign in to the app. */
    public static CustomerAccount openFor(Customer customer, Instant now) {
        return new CustomerAccount(customer.id(), now);
    }

    public UUID id() {
        return id;
    }

    public UUID customerId() {
        return customerId;
    }
}
