package vn.phsms;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

/**
 * Rules inside modules that Spring Modulith ({@link ModularityTest}) does not check (Q07, Q09, Q13, Q64).
 * Web adapters live in packages named {@code web}; the generated contract interfaces live in {@code api}.
 */
class ArchitectureTest {

    private static final String[] WEB_APIS = {
            "jakarta.servlet..", "org.springframework.web..", "org.springframework.http..",
            "org.springframework.security.web..", "org.springframework.security.config.."};
    private static final String[] PERSISTENCE_APIS = {"org.springframework.jdbc..", "org.springframework.dao.."};

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("vn.phsms");
    }

    @Test
    void onlyWebAdaptersUseHttpAndServletApis() {
        ArchRule rule = noClasses()
                .that().resideOutsideOfPackages("..web..", "vn.phsms.api..")
                .should().dependOnClassesThat().resideInAnyPackage(WEB_APIS)
                .because("domain failures and use cases are transport independent; web adapters map them (Q64)");
        rule.check(classes);
    }

    @Test
    void useCasesAndDomainDoNotDependOnWebAdapters() {
        ArchRule rule = noClasses()
                .that().resideOutsideOfPackages("..web..", "vn.phsms.api..")
                .should().dependOnClassesThat().resideInAnyPackage("vn.phsms..web..")
                .because("dependencies point from adapters to the application, not back (Q07)");
        rule.check(classes);
    }

    @Test
    void domainTypesDoNotTouchPersistence() {
        ArchRule rule = noClasses()
                .that().areNotMetaAnnotatedWith(Component.class)
                .and().areNotMetaAnnotatedWith(Configuration.class)
                .and().resideOutsideOfPackages("vn.phsms.infra..", "vn.phsms.api..")
                .should().dependOnClassesThat().resideInAnyPackage(PERSISTENCE_APIS)
                .because("aggregates and value types hold state and rules; persistence adapters are Spring beans (Q09)");
        rule.check(classes);
    }
}
