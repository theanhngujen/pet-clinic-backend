package vn.phsms.catalog;

import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static vn.phsms.catalog.CatalogApi.SERVICE;
import static vn.phsms.catalog.CatalogApi.createService;
import static vn.phsms.catalog.CatalogApi.requestCreateService;
import static vn.phsms.catalog.CatalogApi.uniqueServiceName;
import static vn.phsms.catalog.CatalogApi.weightTier;
import static vn.phsms.catalog.CatalogApi.weightTierFrom;
import static vn.phsms.catalog.CatalogApi.weightTieredService;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import vn.phsms.support.ApiTest;

class PriceServicesByWeightTierTest extends ApiTest {

    @Test
    void admin_prices_a_grooming_service_by_weight_tiers_which_read_back_from_the_lightest() {
        // given
        var admin = asFirstAdmin();
        var grooming = weightTieredService(
                createUniqueServiceCategory(),
                uniqueServiceName(),
                List.of(weightTierFrom("10", 300_000), weightTier("0", "5", 150_000), weightTier("5", "10", 200_000)));

        // when
        var service = createService(admin, grooming);

        // then
        admin.get()
                .uri(SERVICE, service.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.price")
                .isEmpty()
                .jsonPath("$.weightTiers[*].minWeightKg")
                .isEqualTo(List.of(0.0, 5.0, 10.0))
                .jsonPath("$.weightTiers[0].maxWeightKg")
                .isEqualTo(5.0)
                .jsonPath("$.weightTiers[1].maxWeightKg")
                .isEqualTo(10.0)
                .jsonPath("$.weightTiers[2].maxWeightKg")
                .doesNotExist()
                .jsonPath("$.weightTiers[*].price")
                .isEqualTo(List.of(150_000, 200_000, 300_000));
    }

    static Stream<Arguments> overlappingWeightTiers() {
        return Stream.of(
                arguments(named(
                        "two tiers share 5 to 6 kg",
                        List.of(
                                weightTier("0", "6", 150_000),
                                weightTier("5", "10", 200_000),
                                weightTierFrom("10", 1)))),
                arguments(named(
                        "two tiers start at the same weight",
                        List.of(weightTier("0", "5", 150_000), weightTier("0", "8", 200_000), weightTierFrom("8", 1)))),
                arguments(named(
                        "a tier without an upper bound is not the heaviest",
                        List.of(weightTierFrom("0", 150_000), weightTier("5", "10", 200_000)))));
    }

    @ParameterizedTest
    @MethodSource("overlappingWeightTiers")
    void overlapping_weight_tiers_are_refused(List<Map<String, Object>> weightTiers) {
        // given
        var admin = asFirstAdmin();
        var grooming = weightTieredService(createUniqueServiceCategory(), uniqueServiceName(), weightTiers);

        // when
        var response = requestCreateService(admin, grooming);

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("weight-tiers-overlapping");
    }

    static Stream<Arguments> gappedWeightTiers() {
        return Stream.of(
                arguments(named(
                        "no tier covers 5 to 6 kg",
                        List.of(
                                weightTier("0", "5", 150_000),
                                weightTier("6", "10", 200_000),
                                weightTierFrom("10", 1)))),
                arguments(named(
                        "the lightest tier starts above zero",
                        List.of(weightTier("2", "5", 150_000), weightTierFrom("5", 200_000)))),
                arguments(named(
                        "the heaviest tier has an upper bound",
                        List.of(weightTier("0", "5", 150_000), weightTier("5", "10", 200_000)))));
    }

    @ParameterizedTest
    @MethodSource("gappedWeightTiers")
    void gapped_weight_tiers_are_refused(List<Map<String, Object>> weightTiers) {
        // given
        var admin = asFirstAdmin();
        var grooming = weightTieredService(createUniqueServiceCategory(), uniqueServiceName(), weightTiers);

        // when
        var response = requestCreateService(admin, grooming);

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("weight-tiers-gapped");
    }

    @Test
    void weight_tier_whose_upper_bound_is_not_above_its_lower_bound_is_refused() {
        // given
        var admin = asFirstAdmin();
        var grooming = weightTieredService(
                createUniqueServiceCategory(),
                uniqueServiceName(),
                List.of(weightTier("0", "5", 150_000), weightTier("5", "5", 200_000), weightTierFrom("5", 1)));

        // when
        var response = requestCreateService(admin, grooming);

        // then
        response.expectStatus().isBadRequest().expectBody().jsonPath("$.code").isEqualTo("weight-tier-empty");
    }
}
