package com.phs.catalog.repository;

import com.phs.catalog.entity.AutomaticBilling;
import com.phs.catalog.entity.BilledRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AutomaticBillingRepository extends JpaRepository<AutomaticBilling, BilledRecord> {}
