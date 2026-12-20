package vn.phsms.visits.service;

import org.jspecify.annotations.Nullable;
import vn.phsms.visits.entity.Visit;

/**
 * A Visit with the current names of the records it refers to. {@code customerName} is null for a Customer who signed up
 * in the app and has not given it yet.
 */
public record NamedVisit(Visit visit, @Nullable String customerName, String petName, String veterinarianUsername) {}
