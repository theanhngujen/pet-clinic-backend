package vn.phsms.catalog;

import java.util.UUID;

/** A Medicine of the catalog with its current name and the price per unit it costs now, in whole VND. */
public record PricedMedicine(UUID medicineId, String name, long unitPrice) {}
