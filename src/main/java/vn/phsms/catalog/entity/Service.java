package vn.phsms.catalog.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import vn.phsms.shared.ConcurrentModificationException;
import vn.phsms.shared.DomainException;

/**
 * A specific priced item of the chain-wide price list, in one Service Category. A deactivated Service stays readable,
 * so the Visits and Invoices that name it keep their history.
 */
@Entity
@Table(schema = "catalog", name = "service")
public class Service {

    @Id
    private UUID id;

    @Version
    private @Nullable Long version;

    private UUID serviceCategoryId;

    private String name;

    /** Null when the Service is priced by Weight Tiers instead. */
    private @Nullable Long price;

    /** Empty when the Service has a fixed price. */
    @ElementCollection
    @CollectionTable(schema = "catalog", name = "weight_tier", joinColumns = @JoinColumn(name = "service_id"))
    @OrderBy("minWeightKg")
    private List<WeightTier> weightTiers = new ArrayList<>();

    /** Whether it is added only to a Visit with an Anesthesia Consent, or one that goes on without it. */
    private boolean requiresAnesthesia;

    private boolean active;

    private Instant createdAt;

    protected Service() {
        // For JPA.
    }

    private Service(UUID serviceCategoryId, String name, boolean requiresAnesthesia, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.serviceCategoryId = serviceCategoryId;
        this.name = name;
        this.requiresAnesthesia = requiresAnesthesia;
        this.active = true;
        this.createdAt = createdAt;
    }

    /** A new Service with a fixed price, or priced by Weight Tiers, active from the start. */
    public static Service create(
            UUID serviceCategoryId,
            String name,
            @Nullable Long price,
            Collection<WeightTier> weightTiers,
            boolean requiresAnesthesia,
            Instant now) {
        var service = new Service(serviceCategoryId, name, requiresAnesthesia, now);
        service.price(price, weightTiers);
        return service;
    }

    /**
     * Replaces the Service's Service Category, name and price and whether it requires anesthesia, provided the Admin
     * edited the version that is stored; otherwise another change came first and this one fails with
     * concurrent-modification. The price rules are those of a new Service. Visits it was added to already stay as they
     * are.
     */
    public void edit(
            UUID serviceCategoryId,
            String name,
            @Nullable Long price,
            Collection<WeightTier> weightTiers,
            boolean requiresAnesthesia,
            long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        price(price, weightTiers);
        this.serviceCategoryId = serviceCategoryId;
        this.name = name;
        this.requiresAnesthesia = requiresAnesthesia;
    }

    /** Stops the Service being added to Visits; it keeps its history. Deactivating it again changes nothing. */
    public void deactivate() {
        this.active = false;
    }

    /**
     * Prices the Service either at a fixed price or by Weight Tiers. Fails with price-or-weight-tiers-required when it
     * is given both or neither, and as {@link #requireEveryWeightPricedOnce} says when the tiers miss or repeat a
     * weight.
     */
    private void price(@Nullable Long price, Collection<WeightTier> weightTiers) {
        if ((price == null) == weightTiers.isEmpty()) {
            throw new DomainException(
                    "price-or-weight-tiers-required",
                    HttpStatus.BAD_REQUEST,
                    "A Service has either a fixed price or Weight Tiers, not both");
        }
        var fromLightest = weightTiers.stream()
                .sorted(Comparator.comparing(WeightTier::minWeightKg))
                .toList();
        requireEveryWeightPricedOnce(fromLightest);
        this.price = price;
        this.weightTiers.clear();
        this.weightTiers.addAll(fromLightest);
    }

    /**
     * Fails unless the Weight Tiers, from the lightest, cover every weight once: with weight-tier-empty when a tier's
     * upper bound is not above its lower bound, with weight-tiers-gapped when a weight from zero up has no tier, and
     * with weight-tiers-overlapping when a weight has two.
     */
    private static void requireEveryWeightPricedOnce(List<WeightTier> fromLightest) {
        if (fromLightest.isEmpty()) {
            return;
        }
        fromLightest.forEach(WeightTier::requireNotEmpty);
        if (fromLightest.getFirst().minWeightKg().signum() != 0) {
            throw gapped("The lightest Weight Tier must start at 0 kg");
        }
        for (var i = 1; i < fromLightest.size(); i++) {
            var lighter = fromLightest.get(i - 1);
            var heavier = fromLightest.get(i);
            var lighterEnd = lighter.maxWeightKg();
            if (lighterEnd == null || heavier.minWeightKg().compareTo(lighterEnd) < 0) {
                throw new DomainException(
                        "weight-tiers-overlapping",
                        HttpStatus.BAD_REQUEST,
                        "The Weight Tiers from " + lighter.minWeightKg() + " kg and from " + heavier.minWeightKg()
                                + " kg overlap");
            }
            if (heavier.minWeightKg().compareTo(lighterEnd) > 0) {
                throw gapped("No Weight Tier covers " + lighterEnd + " kg up to " + heavier.minWeightKg() + " kg");
            }
        }
        if (fromLightest.getLast().maxWeightKg() != null) {
            throw gapped("The heaviest Weight Tier must have no upper bound");
        }
    }

    private static DomainException gapped(String message) {
        return new DomainException("weight-tiers-gapped", HttpStatus.BAD_REQUEST, message);
    }

    /**
     * What the Service costs now for a Pet of this weight: its fixed price whatever the weight, or the price of the
     * Weight Tier the weight falls in. Fails with weight-not-recorded when it is priced by Weight Tiers and the weight
     * is unknown.
     */
    public long priceFor(@Nullable BigDecimal weightKg) {
        if (price != null) {
            return price;
        }
        if (weightKg == null) {
            throw new DomainException(
                    "weight-not-recorded",
                    HttpStatus.CONFLICT,
                    "The Service " + id + " is priced by Weight Tiers, so the weight of the Pet is needed first");
        }
        // The tiers cover every weight from 0 kg once, so the heaviest tier that starts at or below it is the one.
        return weightTiers.stream()
                .filter(tier -> tier.minWeightKg().compareTo(weightKg) <= 0)
                .max(Comparator.comparing(WeightTier::minWeightKg))
                .orElseThrow()
                .price();
    }

    /** Whether the Service is priced by Weight Tiers rather than at a fixed price. */
    public boolean pricedByWeight() {
        return price == null;
    }

    /** Fails with service-deactivated unless the Service is active. */
    public void requireActive() {
        if (!active) {
            throw new DomainException(
                    "service-deactivated", HttpStatus.CONFLICT, "The Service " + id + " is deactivated");
        }
    }

    public UUID id() {
        return id;
    }

    public UUID serviceCategoryId() {
        return serviceCategoryId;
    }

    public String name() {
        return name;
    }

    /** The fixed price in whole VND, or empty when the Service is priced by Weight Tiers. */
    public Optional<Long> price() {
        return Optional.ofNullable(price);
    }

    /** The Weight Tiers from the lightest, or none when the Service has a fixed price. */
    public List<WeightTier> weightTiers() {
        return List.copyOf(weightTiers);
    }

    public boolean requiresAnesthesia() {
        return requiresAnesthesia;
    }

    public boolean active() {
        return active;
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "A Service has a version once it is saved");
    }
}
