package vn.phsms.billing.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.DomainException;

/** The request for payment of everything one completed Visit charges. */
@Entity
@Table(schema = "billing", name = "invoice")
public class Invoice {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private UUID visitId;

    private UUID clinicId;

    private UUID customerId;

    private UUID petId;

    @Enumerated(EnumType.STRING)
    private InvoiceState state;

    /** Never shortened: the database lets the application insert and update lines, but never delete them. */
    @ElementCollection
    @CollectionTable(schema = "billing", name = "invoice_line", joinColumns = @JoinColumn(name = "invoice_id"))
    @OrderColumn(name = "position")
    private List<InvoiceLine> lines = new ArrayList<>();

    private @Nullable Long discountAmount;

    private @Nullable String discountReason;

    private @Nullable UUID discountedBy;

    private long total;

    private Instant issuedAt;

    @Enumerated(EnumType.STRING)
    private @Nullable PaymentMethod paymentMethod;

    private @Nullable Instant paidAt;

    private @Nullable UUID paymentTakenBy;

    @Enumerated(EnumType.STRING)
    private @Nullable PaymentMethod refundMethod;

    private @Nullable String refundReason;

    private @Nullable Instant refundedAt;

    private @Nullable UUID refundedBy;

    protected Invoice() {
        // For JPA.
    }

    /** A new Unpaid Invoice of this Visit, with these lines. */
    public static Invoice issue(
            UUID visitId, UUID clinicId, UUID customerId, UUID petId, List<InvoiceLine> lines, Instant now) {
        var invoice = new Invoice();
        invoice.id = UUID.randomUUID();
        invoice.visitId = visitId;
        invoice.clinicId = clinicId;
        invoice.customerId = customerId;
        invoice.petId = petId;
        invoice.state = InvoiceState.UNPAID;
        invoice.lines.addAll(lines);
        invoice.total = invoice.subtotal();
        invoice.issuedAt = now;
        return invoice;
    }

    /**
     * Charges these lines at these quantities and takes off this Manual Discount, or none, provided the edit is based
     * on the version that is stored; otherwise another change came first and this one fails with
     * concurrent-modification. A line that is left out is charged nothing, and stays to be brought back. Fails with
     * invoice-already-paid once it was paid, with invoice-line-not-found for a line the Invoice does not have, with
     * duplicate-invoice-line, with service-quantity-not-one, and with discount-exceeds-subtotal.
     */
    public void edit(
            List<LineQuantity> lineQuantities,
            @Nullable ManualDiscount manualDiscount,
            UUID staffMemberId,
            long expectedVersion) {
        requireUnpaid();
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        charge(lineQuantities);
        takeOff(manualDiscount, staffMemberId);
    }

    /**
     * Records that this staff member took the whole total in cash. Fails with invoice-already-paid, and with
     * payment-not-full-amount for any other amount.
     */
    public void payInCash(long amount, UUID staffMemberId, Instant now) {
        pay(PaymentMethod.CASH, amount, now);
        paymentTakenBy = staffMemberId;
    }

    /**
     * What a bank transfer has to pay, in whole VND. Fails with invoice-already-paid, and with invoice-nothing-to-pay
     * when the total is zero, which no bank transfers.
     */
    public long amountToTransfer() {
        requireUnpaid();
        if (total == 0) {
            throw new DomainException(
                    "invoice-nothing-to-pay", HttpStatus.CONFLICT, "The Invoice " + id + " has a total of 0 VND");
        }
        return total;
    }

    /** Whether a bank transfer of this amount pays the Invoice: it is Unpaid and this is its whole total. */
    public boolean wouldBePaidBy(long transferredAmount) {
        return state == InvoiceState.UNPAID && transferredAmount == total;
    }

    /**
     * Records that PayOS confirmed a transfer of the whole total. Fails with invoice-already-paid, and with
     * payment-not-full-amount for any other amount.
     */
    public void payByBankTransfer(long amount, Instant now) {
        pay(PaymentMethod.BANK_TRANSFER, amount, now);
    }

    private void pay(PaymentMethod method, long amount, Instant now) {
        requireUnpaid();
        if (amount != total) {
            throw new DomainException(
                    "payment-not-full-amount",
                    HttpStatus.CONFLICT,
                    "The Invoice " + id + " is paid with its total of " + total + " VND at once");
        }
        state = InvoiceState.PAID;
        paymentMethod = method;
        paidAt = now;
    }

    /**
     * Records that the whole total was returned to the Customer, for this reason. Fails with invoice-not-paid before it
     * is paid, and with invoice-already-refunded.
     */
    public void refund(String reason, PaymentMethod method, UUID staffMemberId, Instant now) {
        switch (state) {
            case UNPAID ->
                throw new DomainException(
                        "invoice-not-paid", HttpStatus.CONFLICT, "The Invoice " + id + " has no payment to return");
            case REFUNDED ->
                throw new DomainException(
                        "invoice-already-refunded", HttpStatus.CONFLICT, "The Invoice " + id + " was already refunded");
            case PAID -> {
                state = InvoiceState.REFUNDED;
                refundReason = reason;
                refundMethod = method;
                refundedAt = now;
                refundedBy = staffMemberId;
            }
        }
    }

    /**
     * Refuses to delete it, always: with invoice-already-paid once it was paid, and before that with
     * invoice-not-deletable, since every completed Visit keeps its one Invoice.
     */
    public void refuseDeletion() {
        requireUnpaid();
        throw new DomainException(
                "invoice-not-deletable",
                HttpStatus.CONFLICT,
                "The Invoice " + id + " stays with its Visit; edit it instead");
    }

    /** A Refunded Invoice was paid too, so it stays as it is. */
    private void requireUnpaid() {
        if (state != InvoiceState.UNPAID) {
            throw new DomainException(
                    "invoice-already-paid", HttpStatus.CONFLICT, "The Invoice " + id + " was already paid");
        }
    }

    private void charge(List<LineQuantity> lineQuantities) {
        var quantities = new HashMap<UUID, Integer>();
        for (var line : lineQuantities) {
            if (quantities.put(line.lineId(), line.quantity()) != null) {
                throw new DomainException(
                        "duplicate-invoice-line",
                        HttpStatus.BAD_REQUEST,
                        "The line " + line.lineId() + " may be given once");
            }
        }
        for (var position = 0; position < lines.size(); position++) {
            var line = lines.get(position);
            var given = quantities.remove(line.id());
            var quantity = given == null ? 0 : given;
            if (line.kind() == InvoiceLine.Kind.SERVICE && quantity > 1) {
                throw new DomainException(
                        "service-quantity-not-one",
                        HttpStatus.BAD_REQUEST,
                        "The line " + line.id() + " charges a Service performed once");
            }
            lines.set(position, line.withQuantity(quantity));
        }
        if (!quantities.isEmpty()) {
            throw new DomainException(
                    "invoice-line-not-found",
                    HttpStatus.NOT_FOUND,
                    "The Invoice " + id + " has no line with the id "
                            + quantities.keySet().iterator().next());
        }
    }

    /** Keeps who gave a Manual Discount that stays as it is, whoever edits the Invoice next. */
    private void takeOff(@Nullable ManualDiscount newDiscount, UUID staffMemberId) {
        var subtotal = subtotal();
        var amount = newDiscount == null ? 0 : newDiscount.amount();
        if (amount > subtotal) {
            throw new DomainException(
                    "discount-exceeds-subtotal",
                    HttpStatus.CONFLICT,
                    "The Manual Discount may take off at most the " + subtotal + " VND the lines add up to");
        }
        if (!Objects.equals(newDiscount, manualDiscount().orElse(null))) {
            discountAmount = newDiscount == null ? null : newDiscount.amount();
            discountReason = newDiscount == null ? null : newDiscount.reason();
            discountedBy = newDiscount == null ? null : staffMemberId;
        }
        total = subtotal - amount;
    }

    public UUID id() {
        return id;
    }

    public UUID visitId() {
        return visitId;
    }

    public UUID clinicId() {
        return clinicId;
    }

    public UUID customerId() {
        return customerId;
    }

    public UUID petId() {
        return petId;
    }

    public InvoiceState state() {
        return state;
    }

    /**
     * The Services, then the Medicines, each in the order the Visit recorded them. Those an edit took off are among
     * them, with the quantity zero.
     */
    public List<InvoiceLine> lines() {
        return List.copyOf(lines);
    }

    /** In whole VND, what the lines add up to. */
    public long subtotal() {
        return lines.stream().mapToLong(InvoiceLine::amount).sum();
    }

    /** What Customer Service Staff took off; empty unless they did. */
    public Optional<ManualDiscount> manualDiscount() {
        return discountAmount == null
                ? Optional.empty()
                : Optional.of(new ManualDiscount(discountAmount, Objects.requireNonNull(discountReason)));
    }

    /** In whole VND, what the lines add up to less the Manual Discount: what the Customer pays. */
    public long total() {
        return total;
    }

    public Instant issuedAt() {
        return issuedAt;
    }

    /** How the Customer paid; empty while it is Unpaid. */
    public Optional<PaymentMethod> paymentMethod() {
        return Optional.ofNullable(paymentMethod);
    }

    public Optional<Instant> paidAt() {
        return Optional.ofNullable(paidAt);
    }

    /** Empty unless the money was returned. */
    public Optional<Refund> refund() {
        return state == InvoiceState.REFUNDED
                ? Optional.of(new Refund(
                        Objects.requireNonNull(refundReason),
                        Objects.requireNonNull(refundMethod),
                        Objects.requireNonNull(refundedAt)))
                : Optional.empty();
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "An Invoice has a version once it is saved");
    }
}
