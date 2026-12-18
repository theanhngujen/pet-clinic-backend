package vn.phsms.customers.service;

import java.time.Clock;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.customers.entity.Customer;
import vn.phsms.customers.entity.CustomerAccount;
import vn.phsms.customers.repository.CustomerAccountRepository;
import vn.phsms.customers.repository.CustomerRepository;

@Service
public class CustomerService {

    private static final Logger log = LoggerFactory.getLogger(CustomerService.class);

    private final CustomerRepository customers;
    private final CustomerAccountRepository customerAccounts;
    private final Clock clock;

    CustomerService(CustomerRepository customers, CustomerAccountRepository customerAccounts, Clock clock) {
        this.customers = customers;
        this.customerAccounts = customerAccounts;
        this.clock = clock;
    }

    /**
     * The Customer Account of the Customer with this verified phone number, in E.164 form. The Customer and their
     * Customer Account are created when they do not exist yet. Fails with a data integrity violation when a concurrent
     * sign-in with the same phone number created either first; signing in again then finds them.
     */
    @Transactional
    public CustomerAccount findOrOpenCustomerAccount(String phoneNumber) {
        var customer = customers.findByPhoneNumber(phoneNumber).orElseGet(() -> signUp(phoneNumber));
        return customerAccounts.findByCustomerId(customer.id()).orElseGet(() -> openAccount(customer));
    }

    /** The Customer whose Customer Account this is; fails as unauthenticated when the account does not exist. */
    @Transactional(readOnly = true)
    public Customer getByCustomerAccount(UUID customerAccountId) {
        return customerAccounts
                .findById(customerAccountId)
                .flatMap(account -> customers.findById(account.customerId()))
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException(
                        "The signed-in Customer Account does not exist"));
    }

    /** Replaces the name and contact details of this account's Customer, if {@code expectedVersion} is still theirs. */
    @Transactional
    public Customer editDetailsByCustomerAccount(
            UUID customerAccountId,
            String name,
            @Nullable String email,
            @Nullable String address,
            long expectedVersion) {
        var customer = getByCustomerAccount(customerAccountId);
        customer.editDetails(name, email, address, expectedVersion);
        // Flushed now, so the returned Customer carries their new version.
        var edited = customers.saveAndFlush(customer);
        log.info("Customer {} edited their details", customer.id());
        return edited;
    }

    private Customer signUp(String phoneNumber) {
        var customer = customers.saveAndFlush(Customer.signedUp(phoneNumber, clock.instant()));
        log.info("Created Customer {} at sign-up", customer.id());
        return customer;
    }

    private CustomerAccount openAccount(Customer customer) {
        var account = customerAccounts.saveAndFlush(CustomerAccount.openFor(customer, clock.instant()));
        log.info("Opened Customer Account {} for Customer {}", account.id(), customer.id());
        return account;
    }
}
