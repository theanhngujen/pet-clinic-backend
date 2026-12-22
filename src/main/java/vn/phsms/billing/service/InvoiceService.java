package vn.phsms.billing.service;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.phsms.billing.InvoiceIssued;
import vn.phsms.billing.entity.Invoice;
import vn.phsms.billing.entity.InvoiceLine;
import vn.phsms.billing.entity.LineQuantity;
import vn.phsms.billing.entity.ManualDiscount;
import vn.phsms.billing.entity.PaymentMethod;
import vn.phsms.billing.repository.InvoiceRepository;
import vn.phsms.clinics.ClinicsFacade;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.shared.Actor;
import vn.phsms.shared.DomainException;
import vn.phsms.visits.VisitsFacade;

/**
 * Invoices, as the Customer Service Staff of their Clinic settle them and as their Customer reads them. Another
 * Clinic's Invoice is not found.
 */
@Service
public class InvoiceService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceService.class);

    private final InvoiceRepository invoices;
    private final VisitsFacade visits;
    private final CustomersFacade customers;
    private final ClinicsFacade clinics;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    InvoiceService(
            InvoiceRepository invoices,
            VisitsFacade visits,
            CustomersFacade customers,
            ClinicsFacade clinics,
            ApplicationEventPublisher events,
            Clock clock) {
        this.invoices = invoices;
        this.visits = visits;
        this.customers = customers;
        this.clinics = clinics;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Issues the Invoice of a completed Visit, for its Services performed and its Medicines, and publishes
     * {@link InvoiceIssued}. Does nothing when the Visit has one already: the event registry may deliver the same event
     * again after a failure. Two deliveries at once issue one Invoice, since the database refuses a second one for the
     * same Visit.
     */
    @Transactional
    public void issueFor(UUID visitId) {
        if (invoices.existsByVisitId(visitId)) {
            return;
        }
        var visit = visits.toInvoice(visitId);
        var lines = Stream.concat(
                        visit.services().stream()
                                .map(service -> InvoiceLine.ofService(
                                        service.servicePerformedId(),
                                        service.name(),
                                        service.price(),
                                        service.priceOverrideReason())),
                        visit.medicines().stream()
                                .map(medicine -> InvoiceLine.ofMedicine(
                                        medicine.prescribedMedicineId(),
                                        medicine.name(),
                                        medicine.quantity(),
                                        medicine.unitPrice())))
                .toList();
        var issued = invoices.saveAndFlush(
                Invoice.issue(visitId, visit.clinicId(), visit.customerId(), visit.petId(), lines, clock.instant()));
        events.publishEvent(new InvoiceIssued(issued.id(), issued.customerId(), issued.petId(), issued.clinicId()));
        log.info("Issued Invoice {} of Visit {}", issued.id(), visitId);
    }

    /**
     * The Invoice of a Visit of this staff member's Clinic. Fails with invoice-not-found when there is no such Visit,
     * it is at another Clinic, or it is not completed yet.
     */
    @Transactional(readOnly = true)
    public NamedInvoice ofVisit(Actor staffMember, UUID visitId) {
        return invoices.findByVisitId(visitId)
                .filter(found -> found.clinicId().equals(staffMember.clinicId()))
                .map(found -> withNames(List.of(found)).getFirst())
                .orElseThrow(() -> invoiceNotFound("The Visit " + visitId + " has no Invoice"));
    }

    /**
     * Charges these lines of an Unpaid Invoice of this staff member's Clinic at these quantities and takes off this
     * Manual Discount, or none, if {@code expectedVersion} is still the version of the Invoice. Fails with
     * invoice-not-found when there is none or it is at another Clinic, and as {@link Invoice#edit} does.
     */
    @Transactional
    public NamedInvoice edit(
            Actor staffMember,
            UUID id,
            List<LineQuantity> lineQuantities,
            @Nullable ManualDiscount manualDiscount,
            long expectedVersion) {
        var invoice = lockAtClinicOf(staffMember, id);
        invoice.edit(lineQuantities, manualDiscount, staffMember.id(), expectedVersion);
        // Flushed now, so the returned Invoice carries its new version.
        var edited = invoices.saveAndFlush(invoice);
        log.info("Staff member {} edited Invoice {}", staffMember.id(), id);
        return withNames(List.of(edited)).getFirst();
    }

    /**
     * Records that this staff member took the whole total of an Unpaid Invoice of their Clinic in cash. Fails with
     * invoice-not-found when there is none or it is at another Clinic, with invoice-already-paid, and with
     * payment-not-full-amount.
     */
    @Transactional
    public NamedInvoice payInCash(Actor staffMember, UUID id, long amount) {
        var invoice = lockAtClinicOf(staffMember, id);
        invoice.payInCash(amount, staffMember.id(), clock.instant());
        var paid = invoices.saveAndFlush(invoice);
        log.info("Staff member {} recorded the cash payment of Invoice {}", staffMember.id(), id);
        return withNames(List.of(paid)).getFirst();
    }

    /**
     * Records that the whole total of a Paid Invoice of this staff member's Clinic was returned to the Customer outside
     * the system. Fails with invoice-not-found when there is none or it is at another Clinic, with invoice-not-paid,
     * and with invoice-already-refunded.
     */
    @Transactional
    public NamedInvoice refund(Actor staffMember, UUID id, String reason, PaymentMethod method) {
        var invoice = lockAtClinicOf(staffMember, id);
        invoice.refund(reason, method, staffMember.id(), clock.instant());
        var refunded = invoices.saveAndFlush(invoice);
        log.info("Staff member {} recorded the Refund of Invoice {}", staffMember.id(), id);
        return withNames(List.of(refunded)).getFirst();
    }

    /**
     * Refuses to delete an Invoice of this staff member's Clinic: with invoice-already-paid once it was paid, and
     * before that with invoice-not-deletable. Fails with invoice-not-found when there is none or it is at another
     * Clinic.
     */
    @Transactional(readOnly = true)
    public void refuseDeletion(Actor staffMember, UUID id) {
        getAtClinicOf(staffMember, id).refuseDeletion();
    }

    /**
     * The Invoices of this account's Customer at every Clinic, latest first. Fails as unauthenticated when the account
     * does not exist.
     */
    @Transactional(readOnly = true)
    public List<NamedInvoice> own(UUID customerAccountId) {
        var customerId = customers.customerIdOf(customerAccountId);
        return withNames(invoices.findByCustomerIdOrderByIssuedAtDescIdDesc(customerId));
    }

    /** The Invoice with this id; fails with invoice-not-found when there is none or it is at another Clinic. */
    private Invoice getAtClinicOf(Actor staffMember, UUID id) {
        return atClinicOf(staffMember, id, invoices.findById(id));
    }

    /** As {@link #getAtClinicOf}, and locks the Invoice until the transaction ends, so changes follow each other. */
    private Invoice lockAtClinicOf(Actor staffMember, UUID id) {
        return atClinicOf(staffMember, id, invoices.findLockedById(id));
    }

    private static Invoice atClinicOf(Actor staffMember, UUID id, Optional<Invoice> found) {
        return found.filter(invoice -> invoice.clinicId().equals(staffMember.clinicId()))
                .orElseThrow(() -> invoiceNotFound("No Invoice has the id " + id));
    }

    private static DomainException invoiceNotFound(String message) {
        return new DomainException("invoice-not-found", HttpStatus.NOT_FOUND, message);
    }

    /** These Invoices with their names and lines, which are read here, while the transaction is open. */
    private List<NamedInvoice> withNames(List<Invoice> found) {
        var customerNames =
                customers.customerNames(found.stream().map(Invoice::customerId).toList());
        var petNames = customers.petNames(found.stream().map(Invoice::petId).toList());
        var clinicNames =
                clinics.clinicNames(found.stream().map(Invoice::clinicId).toList());
        return found.stream()
                .map(invoice -> new NamedInvoice(
                        invoice,
                        invoice.lines(),
                        customerNames.get(invoice.customerId()),
                        petNames.get(invoice.petId()),
                        clinicNames.get(invoice.clinicId())))
                .toList();
    }
}
