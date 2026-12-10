package vn.phsms;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/** TC-NFR-023 (NFR-MNT-01, ADR-001): no module cycles and no access to other modules' internals. */
class ModularityTest {

    @Test
    void tc_nfr_023_moduleBoundariesAreRespected() {
        ApplicationModules.of(PhsmsApplication.class).verify();
    }
}
