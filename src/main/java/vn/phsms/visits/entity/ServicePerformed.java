package vn.phsms.visits.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.catalog.PricedService;
import vn.phsms.shared.ConcurrentModificationException;

/**
 * A Service of the catalog performed for the Pet at a Visit, with the name and the list price it had then: a later
 * change of the catalog leaves it as it is. The Visit charges its {@code price}, which is the list price unless a
 * Veterinarian overrode it with a reason.
 */
@Entity
@Table(schema = "visits", name = "service_performed")
public class ServicePerformed {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private UUID visitId;

    private UUID serviceId;

    private String serviceName;

    private long listPrice;

    private long price;

    private @Nullable String priceOverrideReason;

    private boolean pricedByWeight;

    private UUID addedBy;

    private Instant addedAt;

    private @Nullable UUID priceOverriddenBy;

    protected ServicePerformed() {
        // For JPA.
    }

    /** A Service performed at this Visit, charged at its list price. Only {@link Visit} adds one. */
    ServicePerformed(UUID visitId, PricedService service, UUID addedBy, Instant addedAt) {
        this.id = UUID.randomUUID();
        this.visitId = visitId;
        this.serviceId = service.serviceId();
        this.serviceName = service.name();
        this.listPrice = service.price();
        this.price = service.price();
        this.pricedByWeight = service.pricedByWeight();
        this.addedBy = addedBy;
        this.addedAt = addedAt;
    }

    /**
     * Charges another price than the list price, for this reason, provided the Veterinarian read the version that is
     * stored; otherwise another change came first and this one fails with concurrent-modification. Only {@link Visit}
     * overrides one, while it is open.
     */
    void overridePrice(long price, String reason, UUID veterinarianId, long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        this.price = price;
        this.priceOverrideReason = reason;
        this.priceOverriddenBy = veterinarianId;
    }

    /**
     * Takes the list price of the Weight Tier for a corrected weight; the Visit charges it too, unless a Veterinarian
     * overrode the price. Only {@link Visit} prices one again, while it is open.
     */
    void repriceForWeight(long listPrice) {
        this.listPrice = listPrice;
        if (priceOverrideReason == null) {
            this.price = listPrice;
        }
    }

    public UUID id() {
        return id;
    }

    public UUID visitId() {
        return visitId;
    }

    public UUID serviceId() {
        return serviceId;
    }

    /** The name the Service had when it was performed. */
    public String serviceName() {
        return serviceName;
    }

    /** In whole VND, what the catalog asked for the Service when it was performed. */
    public long listPrice() {
        return listPrice;
    }

    /** In whole VND, what the Visit charges for it. */
    public long price() {
        return price;
    }

    /** Whether the list price comes from a Weight Tier, so it follows a correction of the weight of the Visit. */
    public boolean pricedByWeight() {
        return pricedByWeight;
    }

    /** Why a Veterinarian charges another price than the list price; empty unless they did. */
    public Optional<String> priceOverrideReason() {
        return Optional.ofNullable(priceOverrideReason);
    }

    public Instant addedAt() {
        return addedAt;
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Service performed has a version once it is saved");
    }
}
