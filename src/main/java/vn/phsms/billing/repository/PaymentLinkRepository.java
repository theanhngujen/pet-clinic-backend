package vn.phsms.billing.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import vn.phsms.billing.entity.PaymentLink;
import vn.phsms.billing.entity.PaymentLinkState;

/** For {@link vn.phsms.billing.service.PaymentLinkService} only, which says what is locked before links are read. */
public interface PaymentLinkRepository extends JpaRepository<PaymentLink, Long> {

    /** The Invoice to lock before the link with this order code is read. */
    @Query("select link.invoiceId from PaymentLink link where link.orderCode = :orderCode")
    Optional<UUID> findInvoiceIdByOrderCode(long orderCode);

    /** The one link of this Invoice that can still be paid. */
    @Query("select link from PaymentLink link where link.invoiceId = :invoiceId and link.state = OPEN")
    Optional<PaymentLink> findOpenByInvoiceId(UUID invoiceId);

    /** Every link created at this instant or later that can still be paid, latest first. */
    @Query("""
            select link from PaymentLink link
            where link.state = OPEN and link.createdAt >= :since
            order by link.createdAt desc, link.orderCode
            """)
    List<PaymentLink> findOpenCreatedSince(Instant since);

    boolean existsByOrderCodeAndState(long orderCode, PaymentLinkState state);
}
