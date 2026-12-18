package vn.phsms;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Fails the build when a module reaches into another module's internals (anything outside its root package) or when
 * modules depend on each other in a cycle (ADR 0004).
 */
class ModularityTest {

    @Test
    void modules_only_use_each_others_root_package_and_form_no_cycles() {
        // given
        var modules = ApplicationModules.of(PhsmsApplication.class);

        // when / then
        modules.verify();
    }
}
