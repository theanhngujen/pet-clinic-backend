package vn.phsms.visits.service;

import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.CatalogFacade;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.customers.ImplantedMicrochip;
import vn.phsms.shared.Actor;

/**
 * The Microchips implanted at the Visits of a Clinic, as its Veterinarians record them. The Pet keeps them; their
 * numbers are never logged.
 */
@Service
public class MicrochipImplantService {

    private static final Logger log = LoggerFactory.getLogger(MicrochipImplantService.class);

    private final VisitService visits;
    private final ServicePerformedService servicesPerformed;
    private final CatalogFacade catalog;
    private final CustomersFacade customers;

    MicrochipImplantService(
            VisitService visits,
            ServicePerformedService servicesPerformed,
            CatalogFacade catalog,
            CustomersFacade customers) {
        this.visits = visits;
        this.servicesPerformed = servicesPerformed;
        this.catalog = catalog;
        this.customers = customers;
    }

    /**
     * Records the Microchip with this number implanted now at an open Visit of this Veterinarian's Clinic, whoever is
     * assigned to it, and adds the Service an Admin chose for implants to the Visit as
     * {@link ServicePerformedService#addForRecord} does, failing as it does. One with another number is replaced for
     * this reason, and one with this number that staff recorded without a Visit becomes the implant. Fails with
     * visit-not-found when there is no such Visit or it is at another Clinic, with visit-not-open once it is completed,
     * as {@link CustomersFacade#implantMicrochip} does, and with microchip-implant-service-not-chosen.
     */
    @Transactional
    public ImplantedMicrochip implant(
            Actor veterinarian, UUID visitId, String number, @Nullable String replacementReason) {
        // Locked, so an implant that is sent twice finds the first one and is not charged again.
        var visit = visits.lockAtClinicOf(veterinarian, visitId);
        visit.requireOpen();
        var implanted = customers.implantMicrochip(
                visit.petId(), number, replacementReason, visitId, visit.clinicId(), veterinarian.id());
        servicesPerformed.addForRecord(veterinarian, visitId, catalog.serviceOfMicrochipImplants());
        log.info("Veterinarian {} implanted a Microchip at Visit {}", veterinarian.id(), visitId);
        return implanted;
    }
}
