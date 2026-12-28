package com.sareestore.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Applies the architecture rules to the application code. Rules about feature layers allow an empty
 * match because features have no classes until their slices are built; {@link
 * ArchitectureRulesTest} keeps those rules honest.
 */
class ArchitectureTest {

  private static final String ROOT = "com.sareestore";

  private static JavaClasses applicationClasses;

  @BeforeAll
  static void importApplicationClasses() {
    applicationClasses =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);
  }

  @Test
  void controllers_doNotUseRepositories() {
    ArchitectureRules.controllersDoNotUseRepositories(ROOT)
        .allowEmptyShould(true)
        .check(applicationClasses);
  }

  @Test
  void domainAndPersistence_doNotDependOnApi() {
    ArchitectureRules.domainAndPersistenceDoNotDependOnApi(ROOT)
        .allowEmptyShould(true)
        .check(applicationClasses);
  }

  @Test
  void features_useOtherFeaturesOnlyThroughServices() {
    ArchitectureRules.featuresUseOtherFeaturesOnlyThroughServices(ROOT).check(applicationClasses);
  }

  @Test
  void common_dependsOnNoFeature() {
    ArchitectureRules.commonDependsOnNoFeature(ROOT).check(applicationClasses);
  }

  @Test
  void classes_doNotUseFieldInjection() {
    ArchitectureRules.noFieldInjection().check(applicationClasses);
  }

  @Test
  void classes_doNotReadTheSystemClock() {
    ArchitectureRules.noSystemClockReads().check(applicationClasses);
  }

  @Test
  void controllers_areNotTransactional() {
    ArchitectureRules.controllersAreNotTransactional(ROOT)
        .allowEmptyShould(true)
        .check(applicationClasses);
  }

  @Test
  void adminEndpoints_declareTheirAccess() {
    ArchitectureRules.adminEndpointsDeclareTheirAccess(ROOT).check(applicationClasses);
  }
}
