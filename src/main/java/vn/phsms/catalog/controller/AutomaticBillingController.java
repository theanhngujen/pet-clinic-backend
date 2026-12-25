package vn.phsms.catalog.controller;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.phsms.catalog.dto.AutomaticBillingResponse;
import vn.phsms.catalog.dto.ChooseBilledServiceRequest;
import vn.phsms.catalog.entity.BilledRecord;
import vn.phsms.catalog.service.AutomaticBillingService;

/** The Services that records of a Visit are billed as, for the whole chain: staff read them; only Admins choose. */
@RestController
@RequestMapping("/api/v1/automatic-billing")
class AutomaticBillingController {

    private final AutomaticBillingService billings;

    AutomaticBillingController(AutomaticBillingService billings) {
        this.billings = billings;
    }

    @GetMapping("/microchip-implants")
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    AutomaticBillingResponse ofMicrochipImplants() {
        return AutomaticBillingResponse.of(billings.get(BilledRecord.MICROCHIP_IMPLANT));
    }

    /**
     * Implants recorded before keep the Service they added to their Visit. Refused with service-not-found, with
     * service-deactivated, and with concurrent-modification.
     */
    @PutMapping("/microchip-implants")
    @PreAuthorize("hasRole('ADMIN')")
    AutomaticBillingResponse chooseForMicrochipImplants(@Valid @RequestBody ChooseBilledServiceRequest request) {
        return AutomaticBillingResponse.of(
                billings.choose(BilledRecord.MICROCHIP_IMPLANT, request.serviceId(), request.version()));
    }

    @GetMapping("/health-certificates")
    @PreAuthorize("hasAnyRole('ADMIN', 'VETERINARIAN', 'CUSTOMER_SERVICE_STAFF')")
    AutomaticBillingResponse ofHealthCertificates() {
        return AutomaticBillingResponse.of(billings.get(BilledRecord.HEALTH_CERTIFICATE));
    }

    /**
     * Health Certificates issued before keep the Service they added to their Visit. Refused with service-not-found,
     * with service-deactivated, and with concurrent-modification.
     */
    @PutMapping("/health-certificates")
    @PreAuthorize("hasRole('ADMIN')")
    AutomaticBillingResponse chooseForHealthCertificates(@Valid @RequestBody ChooseBilledServiceRequest request) {
        return AutomaticBillingResponse.of(
                billings.choose(BilledRecord.HEALTH_CERTIFICATE, request.serviceId(), request.version()));
    }
}
