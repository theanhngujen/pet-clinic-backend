package vn.phsms.visits.service;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.CatalogFacade;
import vn.phsms.shared.Actor;
import vn.phsms.shared.DomainException;
import vn.phsms.visits.entity.ServicePerformed;
import vn.phsms.visits.repository.AnesthesiaConsentRepository;
import vn.phsms.visits.repository.ServicePerformedRepository;

/** The Services performed at the Visits of a Clinic, as its staff reach them and Admins read them. */
@Service
public class ServicePerformedService {

    private static final Logger log = LoggerFactory.getLogger(ServicePerformedService.class);

    private final VisitService visits;
    private final ServicePerformedRepository servicesPerformed;
    private final AnesthesiaConsentRepository anesthesiaConsents;
    private final CatalogFacade catalog;
    private final Clock clock;

    ServicePerformedService(
            VisitService visits,
            ServicePerformedRepository servicesPerformed,
            AnesthesiaConsentRepository anesthesiaConsents,
            CatalogFacade catalog,
            Clock clock) {
        this.visits = visits;
        this.servicesPerformed = servicesPerformed;
        this.anesthesiaConsents = anesthesiaConsents;
        this.catalog = catalog;
        this.clock = clock;
    }

    /**
     * Adds a Service performed to an open Visit of this staff member's Clinic, at the price the catalog asks now for
     * the weight recorded at the Visit. Fails as {@link VisitService#lockAtClinicOf},
     * {@link CatalogFacade#priceService} and {@link vn.phsms.visits.entity.Visit#performService} do.
     */
    @Transactional
    public ServicePerformed add(Actor staffMember, UUID visitId, UUID serviceId) {
        return add(staffMember, visitId, serviceId, true);
    }

    /**
     * Adds the Service that another record of the Visit, such as a Vaccination, is billed as, in the transaction that
     * saves the record. It is not removed by itself. Fails as {@link #add} does.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    ServicePerformed addForRecord(Actor staffMember, UUID visitId, UUID serviceId) {
        return add(staffMember, visitId, serviceId, false);
    }

    /** The Service performed with this id that another record is billed as, also once it was taken off the Visit. */
    ServicePerformed ofRecord(UUID servicePerformedId) {
        return servicesPerformed.findById(servicePerformedId).orElseThrow();
    }

    private ServicePerformed add(Actor staffMember, UUID visitId, UUID serviceId, boolean addedByHand) {
        var visit = visits.lockAtClinicOf(staffMember, visitId);
        var priced = catalog.priceService(serviceId, visit.weightKg().orElse(null));
        var consentInForce = anesthesiaConsents.existsByVisitIdAndReplacedAtIsNull(visitId);
        var performed = servicesPerformed.saveAndFlush(
                visit.performService(priced, consentInForce, addedByHand, staffMember.id(), clock.instant()));
        log.info("Staff member {} added Service {} to Visit {}", staffMember.id(), serviceId, visitId);
        return performed;
    }

    /**
     * Charges another price for a Service performed at an open Visit of this Veterinarian's Clinic, for this reason, if
     * {@code expectedVersion} is still the version of the Service performed. Fails as
     * {@link VisitService#lockAtClinicOf} does, with service-performed-not-found when the Visit has no such Service
     * performed, and as {@link vn.phsms.visits.entity.Visit#overridePrice} does.
     */
    @Transactional
    public ServicePerformed overridePrice(
            Actor veterinarian,
            UUID visitId,
            UUID servicePerformedId,
            long price,
            String reason,
            long expectedVersion) {
        var visit = visits.lockAtClinicOf(veterinarian, visitId);
        var performed = getAtVisit(visitId, servicePerformedId);
        visit.overridePrice(performed, price, reason, veterinarian.id(), expectedVersion);
        // Flushed now, so the returned Service performed carries its new version.
        var overridden = servicesPerformed.saveAndFlush(performed);
        log.info(
                "Veterinarian {} overrode the price of Service performed {} at Visit {}",
                veterinarian.id(),
                servicePerformedId,
                visitId);
        return overridden;
    }

    /**
     * Removes a Service performed from an open Visit of this staff member's Clinic, keeping who removed it and when.
     * Fails as {@link VisitService#lockAtClinicOf} does, with service-performed-not-found when the Visit has no such
     * Service performed or it was removed already, and as {@link vn.phsms.visits.entity.Visit#removeService} does.
     */
    @Transactional
    public ServicePerformed remove(Actor staffMember, UUID visitId, UUID servicePerformedId) {
        var visit = visits.lockAtClinicOf(staffMember, visitId);
        var performed = getAtVisit(visitId, servicePerformedId);
        visit.removeService(performed, staffMember.id(), clock.instant());
        var removed = servicesPerformed.save(performed);
        log.info(
                "Staff member {} removed Service performed {} from Visit {}",
                staffMember.id(),
                servicePerformedId,
                visitId);
        return removed;
    }

    /**
     * The Services performed at a Visit, in the order they were added, for the staff of its Clinic and Admins. Fails as
     * {@link VisitService#requireReadableBy} does.
     */
    @Transactional(readOnly = true)
    public List<ServicePerformed> listAtVisit(Actor reader, UUID visitId) {
        visits.requireReadableBy(reader, visitId);
        return servicesPerformed.findByVisitIdAndRemovedAtIsNullOrderByAddedAtAscIdAsc(visitId);
    }

    private ServicePerformed getAtVisit(UUID visitId, UUID servicePerformedId) {
        return servicesPerformed
                .findByIdAndVisitIdAndRemovedAtIsNull(servicePerformedId, visitId)
                .orElseThrow(() -> new DomainException(
                        "service-performed-not-found",
                        HttpStatus.NOT_FOUND,
                        "The Visit " + visitId + " has no Service performed with the id " + servicePerformedId));
    }
}
