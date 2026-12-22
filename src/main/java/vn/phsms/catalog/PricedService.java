package vn.phsms.catalog;

import java.util.UUID;

/**
 * A Service of the catalog with its current name and the price it costs now, in whole VND, for one Pet weight.
 * {@code pricedByWeight} is true when that price comes from a Weight Tier, so it changes with the weight.
 */
public record PricedService(UUID serviceId, String name, long price, boolean pricedByWeight) {}
