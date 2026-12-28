package com.sareestore.architecture;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Proves each architecture rule fails on a deliberate violation (fixtures in {@code
 * archfixture.violating}) and passes on correctly layered code ({@code archfixture.compliant}).
 */
class ArchitectureRulesTest {

  private static final String VIOLATING = "archfixture.violating";
  private static final String COMPLIANT = "archfixture.compliant";

  private static JavaClasses violatingClasses;
  private static JavaClasses compliantClasses;

  @BeforeAll
  static void importFixtures() {
    ClassFileImporter importer = new ClassFileImporter();
    violatingClasses = importer.importPackages(VIOLATING);
    compliantClasses = importer.importPackages(COMPLIANT);
  }

  @Test
  void controllersDoNotUseRepositories_whenControllerUsesRepository_fails() {
    assertViolation(
        ArchitectureRules.controllersDoNotUseRepositories(VIOLATING), "RepositoryUsingController");
  }

  @Test
  void domainAndPersistenceDoNotDependOnApi_whenServiceUsesApiDto_fails() {
    assertViolation(
        ArchitectureRules.domainAndPersistenceDoNotDependOnApi(VIOLATING), "ApiDependentService");
  }

  @Test
  void featuresUseOtherFeaturesOnlyThroughServices_whenFeatureUsesForeignRepository_fails() {
    assertViolation(
        ArchitectureRules.featuresUseOtherFeaturesOnlyThroughServices(VIOLATING),
        "CrossFeatureService");
  }

  @Test
  void commonDependsOnNoFeature_whenCommonUsesFeatureClass_fails() {
    assertViolation(
        ArchitectureRules.commonDependsOnNoFeature(VIOLATING), "FeatureDependentHelper");
  }

  @Test
  void noFieldInjection_whenFieldIsAutowired_fails() {
    assertViolation(ArchitectureRules.noFieldInjection(), "FieldInjectedService");
  }

  @Test
  void noSystemClockReads_whenInstantNowIsCalled_fails() {
    assertViolation(ArchitectureRules.noSystemClockReads(), "SystemClockService");
  }

  @Test
  void controllersAreNotTransactional_whenControllerMethodIsTransactional_fails() {
    assertViolation(
        ArchitectureRules.controllersAreNotTransactional(VIOLATING), "TransactionalController");
  }

  @Test
  void adminEndpointsDeclareTheirAccess_whenOneDoesNot_fails() {
    assertViolation(
        ArchitectureRules.adminEndpointsDeclareTheirAccess(VIOLATING), "UndeclaredAdminController");
  }

  @Test
  void allRules_whenCodeIsLayeredCorrectly_pass() {
    assertThatCode(
            () -> {
              ArchitectureRules.controllersDoNotUseRepositories(COMPLIANT).check(compliantClasses);
              ArchitectureRules.domainAndPersistenceDoNotDependOnApi(COMPLIANT)
                  .check(compliantClasses);
              ArchitectureRules.featuresUseOtherFeaturesOnlyThroughServices(COMPLIANT)
                  .check(compliantClasses);
              ArchitectureRules.commonDependsOnNoFeature(COMPLIANT).check(compliantClasses);
              ArchitectureRules.noFieldInjection().check(compliantClasses);
              ArchitectureRules.noSystemClockReads().check(compliantClasses);
              ArchitectureRules.controllersAreNotTransactional(COMPLIANT).check(compliantClasses);
              ArchitectureRules.adminEndpointsDeclareTheirAccess(COMPLIANT).check(compliantClasses);
            })
        .doesNotThrowAnyException();
  }

  private static void assertViolation(ArchRule rule, String offendingClass) {
    assertThatThrownBy(() -> rule.check(violatingClasses))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining(offendingClass);
  }
}
