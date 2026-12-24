package vn.phsms.customers.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import vn.phsms.customers.entity.Customer;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    /** Finds a Customer by a phone number already in E.164 form. */
    Optional<Customer> findByPhoneNumber(String phoneNumber);

    /** The Customer with this id, whom no other transaction holds or changes until this one ends. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Customer> findLockedById(UUID id);

    /** The Customer with this phone number in E.164 form, locked as by {@link #findLockedById}. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Customer> findLockedByPhoneNumber(String phoneNumber);

    /** The Customer with this id, whom no other transaction changes until this one ends. Several may hold them. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<Customer> findHeldById(UUID id);

    /** The Customer with this phone number in E.164 form, held as by {@link #findHeldById}. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<Customer> findHeldByPhoneNumber(String phoneNumber);

    /** Whether a Customer has this phone number, already in E.164 form. */
    boolean existsByPhoneNumber(String phoneNumber);
}
