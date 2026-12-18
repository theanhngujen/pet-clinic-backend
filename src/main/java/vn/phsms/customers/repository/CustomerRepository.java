package vn.phsms.customers.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.customers.entity.Customer;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    /** Finds a Customer by a phone number already in E.164 form. */
    Optional<Customer> findByPhoneNumber(String phoneNumber);

    /** Whether a Customer has this phone number, already in E.164 form. */
    boolean existsByPhoneNumber(String phoneNumber);
}
