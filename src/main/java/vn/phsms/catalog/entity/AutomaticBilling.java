package vn.phsms.catalog.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import vn.phsms.shared.ConcurrentModificationException;

/**
 * Which Service of the price list one kind of record of a Visit is billed as, for the whole chain. An Admin chooses it;
 * until then no such record can be made. There is one for each {@link BilledRecord} from the start.
 */
@Entity
@Table(schema = "catalog", name = "automatic_billing")
public class AutomaticBilling {

    @Id
    @Enumerated(EnumType.STRING)
    private BilledRecord billedRecord;

    @Version
    private @Nullable Long version;

    private @Nullable UUID serviceId;

    protected AutomaticBilling() {
        // For JPA.
    }

    /**
     * Bills the records made from now on as this Service, or takes the choice back when it is null, provided the Admin
     * read the version that is stored; otherwise another change came first and this one fails with
     * concurrent-modification. Services already added to Visits stay as they are.
     */
    public void choose(@Nullable UUID serviceId, long expectedVersion) {
        if (version == null || version != expectedVersion) {
            throw new ConcurrentModificationException();
        }
        this.serviceId = serviceId;
    }

    /** The Service an Admin chose; empty while none is chosen. It may have been deactivated since. */
    public Optional<UUID> serviceId() {
        return Optional.ofNullable(serviceId);
    }

    /** The optimistic-lock version, which grows with every change. */
    public long savedVersion() {
        return Objects.requireNonNull(version, "An automatic billing is saved from the start");
    }
}
