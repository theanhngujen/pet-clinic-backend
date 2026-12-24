package vn.phsms.visits.service;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.catalog.CatalogFacade;
import vn.phsms.shared.Actor;
import vn.phsms.visits.entity.PrescribedMedicine;
import vn.phsms.visits.repository.PrescribedMedicineRepository;

/** The Prescriptions of the Visits of a Clinic, as its staff reach them and Admins read them. */
@Service
public class PrescriptionService {

    private static final Logger log = LoggerFactory.getLogger(PrescriptionService.class);

    private final VisitService visits;
    private final PrescribedMedicineRepository prescribedMedicines;
    private final CatalogFacade catalog;
    private final Clock clock;

    PrescriptionService(
            VisitService visits, PrescribedMedicineRepository prescribedMedicines, CatalogFacade catalog, Clock clock) {
        this.visits = visits;
        this.prescribedMedicines = prescribedMedicines;
        this.catalog = catalog;
        this.clock = clock;
    }

    /**
     * Adds a Medicine to the Prescription of an open Visit of this Veterinarian's Clinic, dispensed at the unit price
     * the catalog asks now. Fails with visit-not-found when there is no such Visit or it is at another Clinic, with
     * visit-not-open once it is completed, with medicine-not-found, and with medicine-deactivated.
     */
    @Transactional
    public PrescribedMedicine prescribe(
            Actor veterinarian, UUID visitId, UUID medicineId, String dosage, int quantity) {
        var visit = visits.lockAtClinicOf(veterinarian, visitId);
        var priced = catalog.priceMedicine(medicineId);
        var prescribed = prescribedMedicines.saveAndFlush(
                visit.prescribe(priced, dosage, quantity, veterinarian.id(), clock.instant()));
        log.info("Veterinarian {} prescribed Medicine {} at Visit {}", veterinarian.id(), medicineId, visitId);
        return prescribed;
    }

    /**
     * The Prescription of a Visit, in the order it was written, for the staff of its Clinic and Admins. Fails with
     * visit-not-found when there is no such Visit, and for staff of another Clinic.
     */
    @Transactional(readOnly = true)
    public List<PrescribedMedicine> listAtVisit(Actor reader, UUID visitId) {
        visits.requireReadableBy(reader, visitId);
        return prescribedMedicines.findByVisitIdOrderByPrescribedAtAscIdAsc(visitId);
    }
}
