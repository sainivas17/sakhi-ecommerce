package com.sareestore.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.sareestore.common.security.AdminAccess;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.library.GeneralCodingRules;
import jakarta.persistence.Entity;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Optional;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.repository.Repository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The layering and coding rules from STANDARDS §2.1, §2.2, §2.4 and §2.6, written once and
 * parameterised by root package. {@link ArchitectureTest} applies them to the application; {@link
 * ArchitectureRulesTest} proves each one catches a deliberate violation.
 *
 * <p>A feature is the first package below the root ({@code com.sareestore.product}); {@code common}
 * is the shared package.
 */
final class ArchitectureRules {

  private static final String COMMON = "common";
  private static final String API = "..api..";
  private static final String DOMAIN = "..domain..";
  private static final String PERSISTENCE = "..persistence..";
  private static final String NOW = "now";

  private ArchitectureRules() {}

  /** STANDARDS §2.1: a controller never touches a repository. */
  static ArchRule controllersDoNotUseRepositories(String root) {
    return noClasses()
        .that()
        .resideInAPackage(root + API)
        .or()
        .areAnnotatedWith(RestController.class)
        .or()
        .areAnnotatedWith(Controller.class)
        .should()
        .dependOnClassesThat()
        .resideInAPackage(root + PERSISTENCE)
        .orShould()
        .dependOnClassesThat()
        .areAssignableTo(Repository.class)
        .because("the dependency direction is controller -> service -> repository");
  }

  /** STANDARDS §2.1: dependencies point inwards, from {@code api} to {@code domain}. */
  static ArchRule domainAndPersistenceDoNotDependOnApi(String root) {
    return noClasses()
        .that()
        .resideInAnyPackage(root + DOMAIN, root + PERSISTENCE)
        .should()
        .dependOnClassesThat()
        .resideInAPackage(root + API)
        .because("the dependency direction is controller -> service -> repository");
  }

  /** STANDARDS §2.1: another feature's repository or entity is never used directly. */
  static ArchRule featuresUseOtherFeaturesOnlyThroughServices(String root) {
    return classes()
        .that()
        .resideInAPackage(root + "..")
        .should(notUseAnotherFeaturesRepositoriesOrEntities(root));
  }

  /** STANDARDS §2.1: {@code common} depends on no feature. */
  static ArchRule commonDependsOnNoFeature(String root) {
    String common = root + "." + COMMON + "..";
    return noClasses()
        .that()
        .resideInAPackage(common)
        .should()
        .dependOnClassesThat(
            resideInAPackage(root + "..")
                .and(not(resideInAPackage(common)))
                .and(not(resideInAPackage(root))))
        .as("common should depend on no feature");
  }

  /** STANDARDS §2.2: constructor injection only. */
  static ArchRule noFieldInjection() {
    return GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;
  }

  /** STANDARDS §2.4: time comes from the injected {@code Clock}. */
  static ArchRule noSystemClockReads() {
    return noClasses()
        .should()
        .callMethod(Instant.class, NOW)
        .orShould()
        .callMethod(LocalDateTime.class, NOW)
        .orShould()
        .callMethod(LocalDate.class, NOW)
        .orShould()
        .callMethod(OffsetDateTime.class, NOW)
        .orShould()
        .callMethod(ZonedDateTime.class, NOW)
        .orShould()
        .callMethod(System.class, "currentTimeMillis")
        .because("time comes from the injected Clock, e.g. Instant.now(clock)");
  }

  /** STANDARDS §2.3, §2.4: controllers have no transactions; services own them. */
  static ArchRule controllersAreNotTransactional(String root) {
    ArchRule onClasses =
        noClasses()
            .that()
            .resideInAPackage(root + API)
            .should()
            .beAnnotatedWith(Transactional.class)
            .orShould()
            .beAnnotatedWith(jakarta.transaction.Transactional.class);
    ArchRule onMethods =
        noMethods()
            .that()
            .areDeclaredInClassesThat()
            .resideInAPackage(root + API)
            .should()
            .beAnnotatedWith(Transactional.class)
            .orShould()
            .beAnnotatedWith(jakarta.transaction.Transactional.class);
    return CompositeArchRule.of(onClasses)
        .and(onMethods)
        .because("@Transactional belongs on service methods only");
  }

  /** STANDARDS §2.6: every admin endpoint declares its required role explicitly. */
  static ArchRule adminEndpointsDeclareTheirAccess(String root) {
    return methods()
        .that()
        .areDeclaredInClassesThat()
        .resideInAPackage(root + API)
        .and(areAdminEndpoints())
        .should(declareTheirAccess())
        .as("admin endpoints should declare who may call them with @PreAuthorize");
  }

  private static DescribedPredicate<JavaMethod> areAdminEndpoints() {
    return DescribedPredicate.describe(
        "are admin endpoints",
        method -> {
          RequestMapping onMethod =
              AnnotatedElementUtils.findMergedAnnotation(method.reflect(), RequestMapping.class);
          if (onMethod == null) {
            return false;
          }
          RequestMapping onClass =
              AnnotatedElementUtils.findMergedAnnotation(
                  method.getOwner().reflect(), RequestMapping.class);
          return startsWithAdminPath(onMethod) || (onClass != null && startsWithAdminPath(onClass));
        });
  }

  private static boolean startsWithAdminPath(RequestMapping mapping) {
    return Arrays.stream(mapping.path()).anyMatch(path -> path.startsWith(AdminAccess.PATH_PREFIX));
  }

  private static ArchCondition<JavaMethod> declareTheirAccess() {
    return new ArchCondition<>("declare their access") {
      @Override
      public void check(JavaMethod method, ConditionEvents events) {
        if (!AnnotatedElementUtils.hasAnnotation(method.reflect(), PreAuthorize.class)) {
          events.add(SimpleConditionEvent.violated(method, method.getFullName()));
        }
      }
    };
  }

  private static ArchCondition<JavaClass> notUseAnotherFeaturesRepositoriesOrEntities(String root) {
    return new ArchCondition<>("only use other features through their services") {
      @Override
      public void check(JavaClass javaClass, ConditionEvents events) {
        Optional<String> ownFeature = featureOf(root, javaClass);
        if (ownFeature.isEmpty()) {
          return;
        }
        for (Dependency dependency : javaClass.getDirectDependenciesFromSelf()) {
          JavaClass target = dependency.getTargetClass();
          boolean otherFeature =
              featureOf(root, target)
                  .filter(feature -> !feature.equals(ownFeature.get()))
                  .isPresent();
          if (otherFeature && isRepositoryOrEntity(target)) {
            events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
          }
        }
      }
    };
  }

  private static boolean isRepositoryOrEntity(JavaClass javaClass) {
    return javaClass.getPackageName().contains(".persistence")
        || javaClass.isAnnotatedWith(Entity.class)
        || javaClass.isAssignableTo(Repository.class);
  }

  /** The feature a class belongs to, or empty for classes outside a feature or in common. */
  private static Optional<String> featureOf(String root, JavaClass javaClass) {
    String packageName = javaClass.getPackageName();
    String prefix = root + ".";
    if (!packageName.startsWith(prefix)) {
      return Optional.empty();
    }
    String feature = packageName.substring(prefix.length()).split("\\.", 2)[0];
    return COMMON.equals(feature) ? Optional.empty() : Optional.of(feature);
  }
}
