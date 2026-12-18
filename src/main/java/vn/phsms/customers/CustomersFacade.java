package vn.phsms.customers;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import vn.phsms.customers.entity.PhoneNumber;
import vn.phsms.customers.service.CustomerService;

/** What other modules may ask of the customers module. */
@Service
public class CustomersFacade {

    private static final Logger log = LoggerFactory.getLogger(CustomersFacade.class);

    private final CustomerService customers;

    CustomersFacade(CustomerService customers) {
        this.customers = customers;
    }

    /**
     * The id of the Customer Account of the Customer with this phone number, which Firebase verified.
     * The account attaches to the Customer who already has the number, so they keep their Pets and history; the
     * Customer and the account are created when they do not exist yet.
     */
    public UUID customerAccountIdFor(String verifiedPhoneNumber) {
        var phoneNumber = PhoneNumber.parse(verifiedPhoneNumber);
        try {
            return customers.findOrOpenCustomerAccount(phoneNumber).id();
        } catch (DataIntegrityViolationException raced) {
            // The violation is not logged: its message holds the phone number.
            log.info("A concurrent sign-in created the Customer or Customer Account first; using theirs");
            try {
                return customers.findOrOpenCustomerAccount(phoneNumber).id();
            } catch (RuntimeException retryFailure) {
                retryFailure.addSuppressed(raced);
                throw retryFailure;
            }
        }
    }
}
