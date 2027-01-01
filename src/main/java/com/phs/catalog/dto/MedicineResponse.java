package com.phs.catalog.dto;

import com.phs.catalog.entity.Medicine;
import java.util.UUID;

/**
 * A Medicine as the API shows it, with its price per unit in whole VND; {@code active} is false once it is deactivated.
 * An edit sends back the {@code version} it is based on.
 */
public record MedicineResponse(UUID id, String name, long price, boolean active, long version) {

    public static MedicineResponse of(Medicine medicine) {
        return new MedicineResponse(
                medicine.id(), medicine.name(), medicine.price(), medicine.active(), medicine.savedVersion());
    }
}
