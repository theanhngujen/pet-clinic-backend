package vn.phsms.customers.service;

import java.time.Clock;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.customers.CustomerAccountClosed;
import vn.phsms.customers.entity.Customer;
import vn.phsms.customers.entity.CustomerAccount;
import vn.phsms.customers.entity.PhoneNumber;
import vn.phsms.customers.repository.CustomerAccountRepository;
import vn.phsms.customers.repository.CustomerRepository;
import vn.phsms.customers.repository.PetRepository;
import vn.phsms.shared.DatabaseConstraint;
import vn.phsms.shared.DomainException;

@Service
public class CustomerService {

    private static final Logger log = LoggerFactory.getLogger(CustomerService.class);
    private static final String DUPLICATE_PHONE = "duplicate-phone";
    /** The unique constraint on {@code customers.customer.phone_number}. */
    private static final DatabaseConstraint PHONE_NUMBER_CONSTRAINT =
            new DatabaseConstraint("customer_phone_number_key");

    private final CustomerRepository customers;
    private final CustomerAccountRepository customerAccounts;
    private final PetRepository pets;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    CustomerService(
            CustomerRepository customers,
            CustomerAccountRepository customerAccounts,
            PetRepository pets,
            ApplicationEventPublisher events,
            Clock clock) {
        this.customers = customers;
        this.customerAccounts = customerAccounts;
        this.pets = pets;
        this.events = events;
        this.clock = clock;
    }

    /**
     * The Customer Account of the Customer with this verified phone number. The Customer and their Customer Account are
     * created when they do not exist yet. Fails with a data integrity violation when a concurrent sign-in with the same
     * phone number created either first; signing in again then finds them.
     */
    @Transactional
    public CustomerAccount findOrOpenCustomerAccount(PhoneNumber phoneNumber) {
        // Held, so a change of the phone number closes the account opened here, or comes first and leaves no Customer
        // with this number.
        var customer = customers.findHeldByPhoneNumber(phoneNumber.e164()).orElseGet(() -> signUp(phoneNumber));
        return customerAccounts.findByCustomerId(customer.id()).orElseGet(() -> openAccount(customer));
    }

    /** Creates a Customer without a Customer Account, for someone served at the front desk. */
    @Transactional
    public Customer create(String name, PhoneNumber phoneNumber) {
        if (customers.existsByPhoneNumber(phoneNumber.e164())) {
            throw duplicatePhone(null);
        }
        Customer customer;
        try {
            customer = customers.saveAndFlush(Customer.createdAtFrontDesk(name, phoneNumber, clock.instant()));
        } catch (DataIntegrityViolationException e) {
            if (PHONE_NUMBER_CONSTRAINT.isViolatedBy(e)) {
                // Another request took the phone number between the check and the insert.
                throw duplicatePhone(e);
            }
            throw e;
        }
        log.info("Created Customer {} at the front desk", customer.id());
        return customer;
    }

    /** The phone number is left out of the message: problem details are logged and shown to staff of any Clinic. */
    private static DomainException duplicatePhone(@Nullable Exception cause) {
        var message = "Another Customer already has this phone number";
        return cause == null
                ? new DomainException(DUPLICATE_PHONE, HttpStatus.CONFLICT, message)
                : new DomainException(DUPLICATE_PHONE, HttpStatus.CONFLICT, message, cause);
    }

    /** The Customer with this id; fails with customer-not-found when there is none. */
    @Transactional(readOnly = true)
    public Customer get(UUID id) {
        return customers.findById(id).orElseThrow(() -> customerNotFound(id));
    }

    /**
     * The Customer with this id, who neither changes nor is deleted until the transaction of the caller ends; fails
     * with customer-not-found when there is none.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Customer hold(UUID id) {
        return customers.findHeldById(id).orElseThrow(() -> customerNotFound(id));
    }

    private static DomainException customerNotFound(UUID id) {
        return new DomainException("customer-not-found", HttpStatus.NOT_FOUND, "No Customer has the id " + id);
    }

    /** The name of each of these Customers by their id, leaving out those who signed up and have not given one yet. */
    @Transactional(readOnly = true)
    public Map<UUID, String> namesOf(Collection<UUID> ids) {
        var names = new HashMap<UUID, String>();
        for (var customer : customers.findAllById(ids)) {
            customer.name().ifPresent(name -> names.put(customer.id(), name));
        }
        return names;
    }

    /** The phone number of each of these Customers by their id, in E.164 form. */
    @Transactional(readOnly = true)
    public Map<UUID, String> phoneNumbersOf(Collection<UUID> ids) {
        return customers.findAllById(ids).stream()
                .collect(Collectors.toMap(
                        Customer::id, customer -> customer.phoneNumber().e164()));
    }

    /** The Customer with this phone number, if any. */
    @Transactional(readOnly = true)
    public Optional<Customer> findByPhoneNumber(PhoneNumber phoneNumber) {
        return customers.findByPhoneNumber(phoneNumber.e164());
    }

    /** Whether the Customer has signed in to the app, which opened their Customer Account. */
    @Transactional(readOnly = true)
    public boolean hasCustomerAccount(Customer customer) {
        return customerAccounts.existsByCustomerId(customer.id());
    }

    /** The Customer whose Customer Account this is; fails as unauthenticated when the account does not exist. */
    @Transactional(readOnly = true)
    public Customer getByCustomerAccount(UUID customerAccountId) {
        return customerAccounts
                .findById(customerAccountId)
                .flatMap(account -> customers.findById(account.customerId()))
                .orElseThrow(CustomerService::noSuchCustomerAccount);
    }

    /**
     * The Customer whose Customer Account this is, which stays open until the transaction of the caller ends; fails as
     * unauthenticated when the account does not exist.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Customer holdByCustomerAccount(UUID customerAccountId) {
        return customerAccounts
                .findById(customerAccountId)
                .flatMap(account -> customers.findHeldById(account.customerId()))
                // The account may have been closed while this waited for the Customer.
                .filter(_ -> customerAccounts.existsById(customerAccountId))
                .orElseThrow(CustomerService::noSuchCustomerAccount);
    }

    private static AuthenticationCredentialsNotFoundException noSuchCustomerAccount() {
        return new AuthenticationCredentialsNotFoundException("The signed-in Customer Account does not exist");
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

    /**
     * Replaces the name and contact details of this Customer, if {@code expectedVersion} is still theirs; fails with
     * customer-not-found when there is none.
     */
    @Transactional
    public Customer editDetails(
            UUID id, String name, @Nullable String email, @Nullable String address, long expectedVersion) {
        var customer = get(id);
        customer.editDetails(name, email, address, expectedVersion);
        var edited = customers.saveAndFlush(customer);
        log.info("Edited the details of Customer {} at the front desk", id);
        return edited;
    }

    /**
     * Gives this Customer another phone number, if {@code expectedVersion} is still theirs, and closes their Customer
     * Account: whoever signed in with the old number may be somebody else. The number is taken over from a Customer who
     * never had a Pet, such as the one the app opened for the same person; fails with duplicate-phone when the other
     * Customer has or had a Pet. Changes nothing when the Customer has the number already.
     */
    @Transactional
    public Customer changePhoneNumber(
            UUID id, PhoneNumber newPhoneNumber, long expectedVersion, UUID customerServiceStaffId) {
        var customer = customers.findLockedById(id).orElseThrow(() -> customerNotFound(id));
        if (customer.phoneNumber().equals(newPhoneNumber)) {
            return customer;
        }
        customers.findLockedByPhoneNumber(newPhoneNumber.e164()).ifPresent(this::deleteWithoutPets);
        customer.changePhoneNumber(newPhoneNumber, expectedVersion);
        Customer changed;
        try {
            changed = customers.saveAndFlush(customer);
        } catch (DataIntegrityViolationException e) {
            if (PHONE_NUMBER_CONSTRAINT.isViolatedBy(e)) {
                // Another request took the phone number between the check and the update.
                throw duplicatePhone(e);
            }
            throw e;
        }
        closeAccountOf(changed);
        log.info("Staff member {} changed the phone number of Customer {}", customerServiceStaffId, id);
        return changed;
    }

    /** Fails with duplicate-phone when the Customer has or had a Pet, and with it a history to keep. */
    private void deleteWithoutPets(Customer customer) {
        if (pets.existsByCustomerId(customer.id())) {
            throw duplicatePhone(null);
        }
        closeAccountOf(customer);
        customers.delete(customer);
        // Flushed now: Hibernate would otherwise give the phone number to the other Customer first.
        customers.flush();
        log.info("Deleted Customer {}, who never had a Pet, to free their phone number", customer.id());
    }

    /** Closes the Customer Account of this locked Customer, if they have one. */
    private void closeAccountOf(Customer customer) {
        customerAccounts.findByCustomerId(customer.id()).ifPresent(account -> {
            customerAccounts.delete(account);
            events.publishEvent(new CustomerAccountClosed(account.id(), customer.id(), clock.instant()));
            log.info("Closed Customer Account {} of Customer {}", account.id(), customer.id());
        });
    }

    private Customer signUp(PhoneNumber phoneNumber) {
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
