package vn.phsms.catalog.dto;

import java.util.UUID;
import vn.phsms.catalog.entity.Medicine;

/**
 * A Medicine as the API shows it, with its price per unit in whole VND; {@code active} is false once it is
 * deactivated. An edit sends back the {@code version} it is based on.
 */
public record MedicineResponse(UUID id, String name, long price, boolean active, long version) {

    public static MedicineResponse of(Medicine medicine) {
        return new MedicineResponse(
                medicine.id(), medicine.name(), medicine.price(), medicine.active(), medicine.savedVersion());
    }
}
