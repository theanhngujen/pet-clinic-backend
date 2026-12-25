package vn.phsms.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.phsms.catalog.entity.AutomaticBilling;
import vn.phsms.catalog.entity.BilledRecord;

public interface AutomaticBillingRepository extends JpaRepository<AutomaticBilling, BilledRecord> {}
