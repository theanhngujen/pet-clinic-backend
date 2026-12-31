package vn.phsms.billing.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vn.phsms.billing.entity.Invoice;
import vn.phsms.billing.entity.PaymentLink;
import vn.phsms.billing.entity.PaymentLinkState;
import vn.phsms.billing.payos.ConfirmedTransfer;
import vn.phsms.billing.payos.PayOsClient;
import vn.phsms.billing.payos.PayOsClient.LinkStatus;
import vn.phsms.billing.repository.InvoiceRepository;
import vn.phsms.billing.repository.PaymentLinkRepository;
import vn.phsms.customers.CustomersFacade;
import vn.phsms.shared.Actor;
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.DomainException;

/**
 * The Payment Links with which Invoices are paid by bank transfer. Nothing else reads or changes them. The links to
 * change are read with their Invoice locked, so of two changes at once each sees what the other did: an Invoice never
 * has two open links, nor one for another amount than its total. No transaction is open while PayOS is asked, which may
 * take long when it is unavailable.
 */
@Service
public class PaymentLinkService {

    private static final Logger log = LoggerFactory.getLogger(PaymentLinkService.class);

    private final InvoiceRepository invoices;
    private final PaymentLinkRepository links;
    private final CustomersFacade customers;
    private final PayOsClient payOs;
    private final TransactionTemplate transaction;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    PaymentLinkService(
            InvoiceRepository invoices,
            PaymentLinkRepository links,
            CustomersFacade customers,
            PayOsClient payOs,
            PlatformTransactionManager transactionManager,
            ApplicationEventPublisher events,
            Clock clock) {
        this.invoices = invoices;
        this.links = links;
        this.customers = customers;
        this.payOs = payOs;
        this.transaction = new TransactionTemplate(transactionManager);
        this.events = events;
        this.clock = clock;
    }

    /**
     * The open Payment Link of an Unpaid Invoice of this staff member's Clinic, or a new one when it has none. Fails
     * with {@link InvoiceService#invoiceNotFound} when there is no such Invoice or it is at another Clinic, as
     * {@link Invoice#amountToTransfer} does, with bank-transfer-in-progress while the bank transfers the money, with
     * bank-transfer-amount-differs when PayOS received another sum than the total, with concurrent-modification when
     * the Invoice was edited or paid in the meantime, and as {@link PayOsClient} does.
     *
     * <p>When PayOS received the total but its webhook did not arrive, the Invoice is paid now. This then fails as
     * {@link Invoice#amountToTransfer} does for a Paid one, whoever paid it first.
     */
    public PaymentLink request(Actor staffMember, UUID invoiceId) {
        return request(invoiceId, invoice -> invoice.clinicId().equals(staffMember.clinicId()));
    }

    /**
     * As {@link #request(Actor, UUID)}, for an Invoice of this account's Customer. Another Customer's is not found.
     * Fails as unauthenticated when the account does not exist.
     */
    public PaymentLink requestOwn(UUID customerAccountId, UUID invoiceId) {
        var customerId = customers.customerIdOf(customerAccountId);
        return request(invoiceId, invoice -> invoice.customerId().equals(customerId));
    }

    private PaymentLink request(UUID invoiceId, Predicate<Invoice> isReachable) {
        var requested = transaction.execute(_ -> read(invoiceId, isReachable));
        var openLink = requested.openLink();
        if (openLink != null) {
            var report = payOs.reportOn(openLink.orderCode());
            switch (report.status()) {
                case OPEN -> {
                    requireStillOpen(openLink);
                    return openLink;
                }
                case TRANSFERRING ->
                    throw new DomainException(
                            "bank-transfer-in-progress",
                            HttpStatus.CONFLICT,
                            "The Invoice " + invoiceId + " is Paid once PayOS confirms the transfer that was made");
                case RECEIVED -> {
                    recordTransfer(new ConfirmedTransfer(openLink.orderCode(), report.amountReceived()));
                    var unpaid = transaction.execute(_ -> read(invoiceId, isReachable));
                    if (unpaid.invoiceVersion() != requested.invoiceVersion()) {
                        throw new ConcurrentModificationException();
                    }
                    throw new DomainException(
                            "bank-transfer-amount-differs",
                            HttpStatus.CONFLICT,
                            "PayOS received " + report.amountReceived() + " VND for the Invoice " + invoiceId
                                    + ", whose total is " + unpaid.amount() + " VND");
                }
                case CLOSED -> log.info("PayOS closed Payment Link {}; replacing it", openLink.orderCode());
            }
        }
        var orderCode = PaymentLink.newOrderCode();
        var created = payOs.create(orderCode, requested.amount());
        var newLink = PaymentLink.open(
                orderCode, invoiceId, requested.amount(), created.checkoutUrl(), created.qrCode(), clock.instant());
        return transaction
                .execute(_ -> keep(newLink, invoiceId, requested.invoiceVersion(), openLink))
                .orElseThrow(ConcurrentModificationException::new);
    }

    private RequestedLink read(UUID invoiceId, Predicate<Invoice> isReachable) {
        var invoice = invoices.findById(invoiceId)
                .filter(isReachable)
                .orElseThrow(() -> InvoiceService.invoiceNotFound("No Invoice has the id " + invoiceId));
        return new RequestedLink(
                invoice.amountToTransfer(),
                invoice.savedVersion(),
                links.findOpenByInvoiceId(invoiceId).orElse(null));
    }

    /** Fails with concurrent-modification when the Invoice was edited or paid while PayOS answered. */
    private void requireStillOpen(PaymentLink link) {
        if (!links.existsByOrderCodeAndState(link.orderCode(), PaymentLinkState.OPEN)) {
            throw new ConcurrentModificationException();
        }
    }

    /**
     * Saves the link PayOS created, in place of the one it closed, if any. When another request opened a link first,
     * that one is returned and the new one cancelled. When the Invoice is no longer at this version, it was edited or
     * paid while PayOS answered: the new link is cancelled and nothing is returned.
     */
    private Optional<PaymentLink> keep(
            PaymentLink newLink, UUID invoiceId, long invoiceVersion, @Nullable PaymentLink closedLink) {
        var invoice = invoices.findLockedById(invoiceId).orElseThrow();
        if (invoice.savedVersion() != invoiceVersion) {
            events.publishEvent(new PaymentLinkCancelled(newLink.orderCode()));
            return Optional.empty();
        }
        var openLink = links.findOpenByInvoiceId(invoiceId);
        if (openLink.isPresent()) {
            var link = openLink.get();
            if (closedLink == null || link.orderCode() != closedLink.orderCode()) {
                events.publishEvent(new PaymentLinkCancelled(newLink.orderCode()));
                return openLink;
            }
            link.cancel();
            // Flushed before the new link is inserted, since the database allows one open link for each Invoice.
            links.saveAndFlush(link);
        }
        log.info("Created Payment Link {} of Invoice {}", newLink.orderCode(), invoiceId);
        return Optional.of(links.save(newLink));
    }

    /**
     * Records a transfer PayOS confirmed as the payment of the Invoice its Payment Link was created for, even when that
     * link was cancelled before. Cancels the link that is open instead, as {@link #cancelOpenLinkOf} does. Changes
     * nothing when the transfer was recorded before, when no link has its order code, or when it does not pay the
     * Invoice, as {@link Invoice#wouldBePaidBy} tells: the Invoice was paid another way or edited in the meantime.
     */
    public void recordTransfer(ConfirmedTransfer transfer) {
        transaction.executeWithoutResult(_ -> payWith(transfer));
    }

    private void payWith(ConfirmedTransfer transfer) {
        var orderCode = transfer.orderCode();
        var invoice = links.findInvoiceIdByOrderCode(orderCode)
                .flatMap(invoices::findLockedById)
                .orElse(null);
        if (invoice == null) {
            log.warn("Ignored a transfer for {}, which is no Payment Link", orderCode);
            return;
        }
        var link = links.findById(orderCode).orElseThrow();
        if (link.isPaid()) {
            log.info("Ignored the repeated confirmation of Payment Link {}", orderCode);
            return;
        }
        if (!invoice.wouldBePaidBy(transfer.amount())) {
            log.warn(
                    "The transfer of Payment Link {} does not pay Invoice {}, which is {}: return the money by hand",
                    orderCode,
                    invoice.id(),
                    invoice.state());
            return;
        }
        invoice.payByBankTransfer(transfer.amount(), clock.instant());
        link.markPaid();
        cancelOpenLinkOf(invoice);
        log.info("PayOS confirmed the bank transfer of Invoice {} by Payment Link {}", invoice.id(), orderCode);
    }

    /**
     * Asks PayOS about every open Payment Link created at this instant or later, and records the transfers of whole
     * amounts that no webhook told us of, as {@link #recordTransfer} does. Another sum is left to {@link #request},
     * which tells whoever wants to pay the Invoice. A link PayOS does not answer about is left to the next run and
     * holds up no other. {@link MissedTransferJob} calls this on the jobs connection pool.
     */
    void recordMissedTransfers(Instant since) {
        for (var link : transaction.execute(_ -> links.findOpenCreatedSince(since))) {
            try {
                var report = payOs.reportOn(link.orderCode());
                if (report.status() == LinkStatus.RECEIVED && report.amountReceived() == link.amount()) {
                    recordTransfer(new ConfirmedTransfer(link.orderCode(), report.amountReceived()));
                }
            } catch (DomainException e) {
                log.warn("PayOS did not report on Payment Link {}; the next run asks again", link.orderCode(), e);
            }
        }
    }

    /**
     * Cancels the open Payment Link of this Invoice, if it has one, in the transaction that locked the Invoice and
     * edited or paid it: the link may ask for an earlier total, or for money that was paid already.
     * {@link PaymentLinkCanceller} tells PayOS once that transaction is committed.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    void cancelOpenLinkOf(Invoice lockedInvoice) {
        links.findOpenByInvoiceId(lockedInvoice.id()).ifPresent(link -> {
            link.cancel();
            events.publishEvent(new PaymentLinkCancelled(link.orderCode()));
        });
    }

    /** What an Invoice at this version asks to be transferred, and the link that is open for it, if any. */
    private record RequestedLink(
            long amount, long invoiceVersion, @Nullable PaymentLink openLink) {}
}
