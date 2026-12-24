package vn.phsms.billing.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import vn.phsms.billing.entity.Invoice;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    boolean existsByVisitId(UUID visitId);

    /** The Invoice of this Visit, with its lines loaded. */
    @EntityGraph(attributePaths = "lines")
    Optional<Invoice> findByVisitId(UUID visitId);

    /**
     * The Invoice with this id, locked until the transaction ends, so of an edit, a payment and a Refund at once each
     * sees what the one before it did.
     *
     * <p>Without its lines: joined here, they would be those from before the wait for the lock. Read afterwards, they
     * are the current ones.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Invoice> findLockedById(UUID id);

    /** The Customer's Invoices at every Clinic, latest issued first, with their lines loaded. */
    @EntityGraph(attributePaths = "lines")
    List<Invoice> findByCustomerIdOrderByIssuedAtDescIdDesc(UUID customerId);

    /**
     * The Clinic's Invoices that were paid, refunded or both from {@code from} until before {@code until}, each once,
     * earliest paid first, with their lines loaded.
     */
    @EntityGraph(attributePaths = "lines")
    @Query("""
            select invoice from Invoice invoice
            where invoice.clinicId = :clinicId
              and (invoice.paidAt >= :from and invoice.paidAt < :until
                or invoice.refundedAt >= :from and invoice.refundedAt < :until)
            order by invoice.paidAt, invoice.id
            """)
    List<Invoice> findAtClinicPaidOrRefundedWithin(UUID clinicId, Instant from, Instant until);
}
