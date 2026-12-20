package com.conversationmarketplace;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.assertj.core.api.Assertions.assertThat;

class ArchitectureTest {
    private final JavaClasses classes = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages("com.conversationmarketplace");

    @Test void moduleDependenciesHaveNoCycles() {
        slices().matching("com.conversationmarketplace.(*)..").should().beFreeOfCycles().check(classes);
    }
    @Test void domainsAreFrameworkIndependent() {
        noClasses().that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "org.hibernate..", "jakarta..", "com.fasterxml.jackson..").allowEmptyShould(true).check(classes);
    }
    @Test void apiDoesNotUsePersistenceOrInfrastructure() {
        noClasses().that().resideInAPackage("..api..")
                .should().dependOnClassesThat().resideInAnyPackage("..infrastructure..", "jakarta.persistence..").check(classes);
    }
    @Test void noCrossModuleInternalAccess() {
        for (var source : classes) {
            String sourcePackage = source.getPackageName();
            if (!sourcePackage.startsWith("com.conversationmarketplace.")) continue;
            String sourceModule = sourcePackage.substring("com.conversationmarketplace.".length()).split("[.]")[0];
            for (var dependency : source.getDirectDependenciesFromSelf()) {
                String target = dependency.getTargetClass().getPackageName();
                if (!target.startsWith("com.conversationmarketplace.")) continue;
                String targetModule = target.substring("com.conversationmarketplace.".length()).split("[.]")[0];
                if (!sourceModule.equals(targetModule)) {
                    assertThat(target).as(dependency.getDescription()).contains(".contracts");
                }
            }
        }
    }
}
