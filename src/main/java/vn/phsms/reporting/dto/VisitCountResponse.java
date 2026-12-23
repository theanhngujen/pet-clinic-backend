package vn.phsms.reporting.dto;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * How many Visits of one Clinic had a Service of one Service Category. A Visit with Services of two counts in both, so
 * the lines of a Clinic may add up to more than its Visits. The Service Category is null for the Visits without any
 * Service.
 */
public record VisitCountResponse(
        UUID clinicId,
        String clinicName,
        @Nullable UUID serviceCategoryId,
        @Nullable String serviceCategoryName,
        long visits) {}
