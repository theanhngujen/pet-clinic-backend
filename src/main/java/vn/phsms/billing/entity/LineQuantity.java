package vn.phsms.billing.entity;

import java.util.UUID;

/** How many units of an Invoice line to charge. */
public record LineQuantity(UUID lineId, int quantity) {}
