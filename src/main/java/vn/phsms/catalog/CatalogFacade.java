package vn.phsms.catalog;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import vn.phsms.catalog.service.AutomaticBillingService;
import vn.phsms.catalog.service.MedicineService;
import vn.phsms.catalog.service.ServiceCategoryService;
import vn.phsms.catalog.service.ServiceService;
import vn.phsms.catalog.service.VaccineService;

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
     * What a unit of this Medicine costs now. Fails as {@link MedicineService#get} and
     * {@link vn.phsms.catalog.entity.Medicine#requireActive} do.
     */
    public PricedMedicine priceMedicine(UUID medicineId) {
        var medicine = medicines.get(medicineId);
        medicine.requireActive();
        return new PricedMedicine(medicine.id(), medicine.name(), medicine.price());
    }

    /**
     * The Vaccine with this id, to give it now. Fails as {@link VaccineService#get} and
     * {@link vn.phsms.catalog.entity.Vaccine#requireActive} do.
     */
    public ActiveVaccine activeVaccine(UUID vaccineId) {
        var vaccine = vaccines.get(vaccineId);
        vaccine.requireActive();
        return new ActiveVaccine(
                vaccine.id(), vaccine.name(), vaccine.species(), vaccine.nextDoseIntervalDays(), vaccine.serviceId());
    }

    /**
     * The id of the Service each Microchip implant is billed as, which may be deactivated since it was chosen. Fails as
     * {@link AutomaticBillingService#serviceOfMicrochipImplants} does.
     */
    public UUID serviceOfMicrochipImplants() {
        return billings.serviceOfMicrochipImplants();
    }

    /**
     * The id of the Service each Health Certificate is billed as, which may be deactivated since it was chosen. Fails
     * as {@link AutomaticBillingService#serviceOfHealthCertificates} does.
     */
    public UUID serviceOfHealthCertificates() {
        return billings.serviceOfHealthCertificates();
    }

    /**
     * What this Service costs now for a Pet of this weight: its fixed price, or the price of the Weight Tier the weight
     * falls in. Fails as {@link ServiceService#get}, {@link vn.phsms.catalog.entity.Service#requireActive} and
     * {@link vn.phsms.catalog.entity.Service#priceFor} do.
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
     * a Service already performed keeps following the weight it is priced by. Fails as {@link ServiceService#get} does.
     */
    public long priceForWeight(UUID serviceId, BigDecimal weightKg) {
        return services.get(serviceId).priceFor(weightKg);
    }

    /**
     * Checks that a record of another module may refer to these Service Categories: it fails as
     * {@link ServiceCategoryService#requireAll} does when one of them does not exist. A deactivated one is accepted.
     */
    public void requireServiceCategories(Collection<UUID> serviceCategoryIds) {
        categories.requireAll(serviceCategoryIds);
    }

    /**
     * Whether this Service Category can still be booked: false once it is deactivated. Fails as
     * {@link ServiceCategoryService#get} does.
     */
    public boolean isServiceCategoryActive(UUID serviceCategoryId) {
        return categories.get(serviceCategoryId).active();
    }

    /**
     * Checks that this Service Category can be booked: it fails as {@link ServiceCategoryService#get} and
     * {@link vn.phsms.catalog.entity.ServiceCategory#requireActive} do.
     */
    public void requireActiveServiceCategory(UUID serviceCategoryId) {
        categories.get(serviceCategoryId).requireActive();
    }

    /**
     * Checks that Customers can book this Service Category themselves: it fails as {@link ServiceCategoryService#get}
     * and {@link vn.phsms.catalog.entity.ServiceCategory#requireBookableByCustomers} do.
     */
    public void requireServiceCategoryBookableByCustomers(UUID serviceCategoryId) {
        categories.get(serviceCategoryId).requireBookableByCustomers();
    }

    /** The current name of each of these Service Categories by its id, active or not. */
    public Map<UUID, String> serviceCategoryNames(Collection<UUID> serviceCategoryIds) {
        return categories.namesOf(serviceCategoryIds);
    }
}
