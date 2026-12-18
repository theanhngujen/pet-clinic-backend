package vn.phsms.customers.dto;

import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.customers.entity.Customer;

/**
 * A Customer as the API shows them. {@code name} is null for a Customer who signed up in the app and has not given it
 * yet; {@code email} and {@code address} are null until given. {@code hasCustomerAccount} is false until the Customer
 * signs in to the app. An edit sends back the {@code version} it is based on.
 */
public record CustomerResponse(
        UUID id,
        @Nullable String name,
        String phoneNumber,
        @Nullable String email,
        @Nullable String address,
        boolean hasCustomerAccount,
        long version) {

    public static CustomerResponse of(Customer customer, boolean hasCustomerAccount) {
        return new CustomerResponse(
                customer.id(),
                customer.name().orElse(null),
                customer.phoneNumber().e164(),
                customer.email().orElse(null),
                customer.address().orElse(null),
                hasCustomerAccount,
                customer.savedVersion());
    }
}
