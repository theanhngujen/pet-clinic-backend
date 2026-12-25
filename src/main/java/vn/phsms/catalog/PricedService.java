package vn.phsms.catalog;

import java.util.UUID;

/**
 * A Service of the catalog with its current name and the price it costs now, in whole VND, for one Pet weight.
 * {@code pricedByWeight} is true when that price comes from a Weight Tier, so it changes with the weight.
 * {@code requiresAnesthesia} is true when it needs an Anesthesia Consent, or the decision to go on without one.
 */
public record PricedService(
        UUID serviceId, String name, long price, boolean pricedByWeight, boolean requiresAnesthesia) {}
