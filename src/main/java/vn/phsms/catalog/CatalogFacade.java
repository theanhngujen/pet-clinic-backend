package vn.phsms.catalog;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vn.phsms.catalog.entity.BilledRecord;
import vn.phsms.catalog.service.AutomaticBillingService;
import vn.phsms.catalog.service.MedicineService;
import vn.phsms.catalog.service.ServiceCategoryService;
import vn.phsms.catalog.service.ServiceService;
import vn.phsms.catalog.service.VaccineService;
import vn.phsms.shared.DomainException;

/** What other modules may ask of the catalog module. */
@Service
public class CatalogFacade {

    private final ServiceCategoryService categories;
    private final ServiceService services;
    private final MedicineService medicines;
    private final VaccineService vaccines;
    private final AutomaticBillingService billings;

    CatalogFacade(
            ServiceCategoryService categories,
            ServiceService services,
            MedicineService medicines,
            VaccineService vaccines,
            AutomaticBillingService billings) {
        this.categories = categories;
        this.services = services;
        this.medicines = medicines;
        this.vaccines = vaccines;
        this.billings = billings;
    }

    /**
     * What a unit of this Medicine costs now. Fails with medicine-not-found when there is no such Medicine, and with
     * medicine-deactivated when it is deactivated.
     */
    public PricedMedicine priceMedicine(UUID medicineId) {
        var medicine = medicines.get(medicineId);
        medicine.requireActive();
        return new PricedMedicine(medicine.id(), medicine.name(), medicine.price());
    }

    /**
     * The Vaccine with this id, to give it now. Fails with vaccine-not-found when there is no such Vaccine, and with
     * vaccine-deactivated when it is deactivated.
     */
    public ActiveVaccine activeVaccine(UUID vaccineId) {
        var vaccine = vaccines.get(vaccineId);
        vaccine.requireActive();
        return new ActiveVaccine(
                vaccine.id(), vaccine.name(), vaccine.species(), vaccine.nextDoseIntervalDays(), vaccine.serviceId());
    }

    /**
     * The id of the Service each Microchip implant is billed as, which may be deactivated since it was chosen. Fails
     * with microchip-implant-service-not-chosen while no Admin has chosen one.
     */
    public UUID serviceOfMicrochipImplants() {
        return billings.get(BilledRecord.MICROCHIP_IMPLANT)
                .serviceId()
                .orElseThrow(() -> new DomainException(
                        "microchip-implant-service-not-chosen",
                        HttpStatus.CONFLICT,
                        "No Admin has chosen the Service that Microchip implants are billed as"));
    }

    /**
     * What this Service costs now for a Pet of this weight: its fixed price, or the price of the Weight Tier the weight
     * falls in. Fails with service-not-found when there is no such Service, and with service-deactivated when it is
     * deactivated.
     */
    public PricedService priceService(UUID serviceId, @Nullable BigDecimal weightKg) {
        var service = services.get(serviceId);
        service.requireActive();
        return new PricedService(
                service.id(),
                service.name(),
                service.priceFor(weightKg),
                service.pricedByWeight(),
                service.requiresAnesthesia());
    }

    /**
     * What this Service costs now for a Pet of this weight, as {@link #priceService} says, also once it is deactivated:
     * a Service already performed keeps following the weight it is priced by. Fails with service-not-found when there
     * is no such Service.
     */
    public long priceForWeight(UUID serviceId, BigDecimal weightKg) {
        return services.get(serviceId).priceFor(weightKg);
    }

    /**
     * Checks that a record of another module may refer to these Service Categories: it fails with
     * service-category-not-found when one of them does not exist. A deactivated one is accepted.
     */
    public void requireServiceCategories(Collection<UUID> serviceCategoryIds) {
        categories.requireAll(serviceCategoryIds);
    }

    /**
     * Whether this Service Category can still be booked: false once it is deactivated. Fails with
     * service-category-not-found when there is no such Service Category.
     */
    public boolean isServiceCategoryActive(UUID serviceCategoryId) {
        return categories.get(serviceCategoryId).active();
    }

    /**
     * Checks that this Service Category can be booked: it fails with service-category-not-found when there is no such
     * Service Category, and with service-category-deactivated when it is deactivated.
     */
    public void requireActiveServiceCategory(UUID serviceCategoryId) {
        categories.get(serviceCategoryId).requireActive();
    }

    /**
     * Checks that Customers can book this Service Category themselves: it fails as
     * {@link #requireActiveServiceCategory} does, and with service-category-booked-by-staff-only when only staff book
     * it.
     */
    public void requireServiceCategoryBookableByCustomers(UUID serviceCategoryId) {
        categories.get(serviceCategoryId).requireBookableByCustomers();
    }

    /** The current name of each of these Service Categories by its id, active or not. */
    public Map<UUID, String> serviceCategoryNames(Collection<UUID> serviceCategoryIds) {
        return categories.namesOf(serviceCategoryIds);
    }
}
