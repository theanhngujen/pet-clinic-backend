package vn.phsms.catalog.service;

import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.entity.AutomaticBilling;
import vn.phsms.catalog.entity.BilledRecord;
import vn.phsms.catalog.repository.AutomaticBillingRepository;
import vn.phsms.shared.DomainException;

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
     * The id of the Service each Microchip implant is billed as, which may be deactivated since it was chosen. Fails
     * with microchip-implant-service-not-chosen while no Admin has chosen one.
     */
    @Transactional(readOnly = true)
    public UUID serviceOfMicrochipImplants() {
        return serviceOf(BilledRecord.MICROCHIP_IMPLANT, "microchip-implant-service-not-chosen", "Microchip implants");
    }

    /**
     * The id of the Service each Health Certificate is billed as, which may be deactivated since it was chosen. Fails
     * with health-certificate-service-not-chosen while no Admin has chosen one.
     */
    @Transactional(readOnly = true)
    public UUID serviceOfHealthCertificates() {
        return serviceOf(
                BilledRecord.HEALTH_CERTIFICATE, "health-certificate-service-not-chosen", "Health Certificates");
    }

    private UUID serviceOf(BilledRecord billedRecord, String codeWhenNotChosen, String records) {
        return get(billedRecord)
                .serviceId()
                .orElseThrow(() -> new DomainException(
                        codeWhenNotChosen,
                        HttpStatus.CONFLICT,
                        "No Admin has chosen the Service that " + records + " are billed as"));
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
