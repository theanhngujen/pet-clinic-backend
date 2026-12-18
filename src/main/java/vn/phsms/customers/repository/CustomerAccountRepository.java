package vn.phsms.customers.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.customers.entity.CustomerAccount;

public interface CustomerAccountRepository extends JpaRepository<CustomerAccount, UUID> {

    Optional<CustomerAccount> findByCustomerId(UUID customerId);

    boolean existsByCustomerId(UUID customerId);
}
