package vn.phsms.catalog;

import java.util.UUID;

/** A Service of the catalog with its current name and the price it costs now, in whole VND, for one Pet weight. */
public record PricedService(UUID serviceId, String name, long price) {}
