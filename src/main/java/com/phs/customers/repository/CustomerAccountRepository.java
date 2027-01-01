package com.phs.customers.repository;

import com.phs.customers.entity.CustomerAccount;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerAccountRepository extends JpaRepository<CustomerAccount, UUID> {

    Optional<CustomerAccount> findByCustomerId(UUID customerId);

    boolean existsByCustomerId(UUID customerId);
}
