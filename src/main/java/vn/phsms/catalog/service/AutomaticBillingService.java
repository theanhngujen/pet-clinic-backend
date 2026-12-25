package vn.phsms.catalog.service;

import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.entity.AutomaticBilling;
import vn.phsms.catalog.entity.BilledRecord;
import vn.phsms.catalog.repository.AutomaticBillingRepository;

/** The Services that records of a Visit are billed as, chosen for the whole chain. */
@Service
public class AutomaticBillingService {

    private final AutomaticBillingRepository billings;
    private final ServiceService services;

    AutomaticBillingService(AutomaticBillingRepository billings, ServiceService services) {
        this.billings = billings;
        this.services = services;
    }

    /** What this kind of record is billed as. */
    @Transactional(readOnly = true)
    public AutomaticBilling get(BilledRecord billedRecord) {
        return billings.findById(billedRecord).orElseThrow();
    }

    /**
     * Bills this kind of record as this Service from now on, or takes the choice back when it is null, if
     * {@code expectedVersion} is still the version of the choice. Fails with service-not-found when there is no such
     * Service, and with service-deactivated when it is deactivated.
     */
    @Transactional
    public AutomaticBilling choose(BilledRecord billedRecord, @Nullable UUID serviceId, long expectedVersion) {
        var billing = get(billedRecord);
        if (serviceId != null) {
            services.get(serviceId).requireActive();
        }
        billing.choose(serviceId, expectedVersion);
        // Flushed now, so the returned choice carries its new version.
        return billings.saveAndFlush(billing);
    }
}
