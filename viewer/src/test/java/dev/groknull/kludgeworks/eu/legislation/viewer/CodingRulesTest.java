// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.codeUnits;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

import com.google.devtools.build.runfiles.AutoBazelRepository;
import com.google.devtools.build.runfiles.Runfiles;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.io.IOException;
import java.util.Objects;
import java.util.Optional;
import java.util.jar.JarFile;
import org.jmolecules.ddd.annotation.Repository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests how the application's code writes absence. Each rule is a test of its own:
 *
 * <ul>
 *   <li>A lookup that can find nothing returns an {@link Optional}.
 *   <li>A value that can be absent is {@code @Nullable}, so no field is an {@link Optional}. Record
 *       components are fields. ArchUnit cannot read {@code @Nullable}, because JSpecify's
 *       annotation is a type-use annotation.
 *   <li>No method or constructor takes an {@link Optional}. A parameter that can be absent is
 *       {@code @Nullable}, or the method has an overload without it.
 *   <li>A test class that starts a Spring context or a container has a name that ends in {@code
 *       IT}: the BUILD file gives it the size and the tags of an integration test by that name.
 *   <li>A class with test methods ends in {@code Test} or {@code IT}. Other names run in no suite.
 * </ul>
 */
@AutoBazelRepository
class CodingRulesTest {

  /** The application's own code: its root package and its modules. */
  private static JavaClasses classes;

  @BeforeAll
  static void importTheApplication() {
    classes =
        new ClassFileImporter()
            .withImportOption(new ProductionClasses())
            .importPackages(ViewerApplication.class.getPackageName());
  }

  @Test
  void repositoriesFindOptionals() {
    methods()
        .that()
        .areDeclaredInClassesThat()
        .areMetaAnnotatedWith(Repository.class)
        .and()
        .haveNameStartingWith("find")
        .should()
        .haveRawReturnType(Optional.class)
        .because("a lookup that may find nothing returns an Optional")
        .check(classes);
  }

  @Test
  void noFieldIsAnOptional() {
    fields()
        .should()
        .notHaveRawType(Optional.class)
        .because("a value that may be absent, as a record component, is @Nullable")
        .check(classes);
  }

  @Test
  void noParameterIsAnOptional() {
    codeUnits()
        .should(
            new ArchCondition<JavaCodeUnit>("not take an Optional") {
              @Override
              public void check(JavaCodeUnit occurrence, ConditionEvents events) {
                // The lambdas that javac compiles to synthetic methods take the values they
                // capture as parameters
                if (occurrence.getModifiers().contains(JavaModifier.SYNTHETIC)) {
                  return;
                }
                for (var type : occurrence.getRawParameterTypes()) {
                  if (type.isEquivalentTo(Optional.class)) {
                    events.add(
                        SimpleConditionEvent.violated(
                            occurrence, occurrence.getFullName() + " takes an Optional"));
                  }
                }
              }
            })
        .because("Optional is for return values: a parameter that may be absent is @Nullable")
        .check(classes);
  }

  @Test
  void springAndContainerTestsEndInIT() throws IOException {
    classes()
        .that()
        .areTopLevelClasses()
        .and(HAVE_TEST_METHODS)
        .and(START_SPRING_OR_A_CONTAINER)
        .should()
        .haveSimpleNameEndingWith("IT")
        .because("the BUILD file runs a test as an integration test by its name")
        .check(testClasses());
  }

  @Test
  void classesWithTestMethodsEndInTestOrIT() throws IOException {
    classes()
        .that()
        .areTopLevelClasses()
        .and(HAVE_TEST_METHODS)
        .and(DescribedPredicate.not(RUN_BY_THEIR_OWN_TARGET))
        .should()
        .haveSimpleNameEndingWith("Test")
        .orShould()
        .haveSimpleNameEndingWith("IT")
        .because("the BUILD file runs a test class by its name, and no other class")
        .check(testClasses());
  }

  /** The classes of the jar of the test classes, its runfiles path from the BUILD file. */
  private static JavaClasses testClasses() throws IOException {
    var path = Objects.requireNonNull(System.getProperty("viewer.test-classes"));
    var runfiles =
        Runfiles.preload().withSourceRepository(AutoBazelRepository_CodingRulesTest.NAME);
    try (var jar = new JarFile(Objects.requireNonNull(runfiles.rlocation(path)))) {
      return new ClassFileImporter().importJar(jar);
    }
  }

  /**
   * The BUILD file runs the *KnownBugs classes in their own suites, and VersionsRoundTrip and
   * ComparisonTiming by hand.
   */
  private static final DescribedPredicate<JavaClass> RUN_BY_THEIR_OWN_TARGET =
      DescribedPredicate.describe(
          "are run by a target of their own",
          type ->
              type.getSimpleName().endsWith("KnownBugs")
                  || type.getSimpleName().equals("VersionsRoundTrip")
                  || type.getSimpleName().equals("ComparisonTiming"));

  /** A class with a method that JUnit runs: @Test, @ParameterizedTest and the others. */
  private static final DescribedPredicate<JavaClass> HAVE_TEST_METHODS =
      DescribedPredicate.describe(
          "have test methods",
          type ->
              type.getMethods().stream()
                  .anyMatch(method ->
                      method.isMetaAnnotatedWith(
                          "org.junit.platform.commons.annotation.Testable")));

  /**
   * A class with an annotation of Spring's test packages (@SpringBootTest, @WebMvcTest …) or of
   * Testcontainers, or that uses Testcontainers.
   */
  private static final DescribedPredicate<JavaClass> START_SPRING_OR_A_CONTAINER =
      DescribedPredicate.describe(
          "use a Spring test annotation or Testcontainers",
          type ->
              type.getAnnotations().stream()
                      .map(annotation -> annotation.getRawType().getPackageName())
                      .anyMatch(name ->
                          (name.startsWith("org.springframework.")
                                  && (name.contains(".test.") || name.endsWith(".test")))
                              || name.startsWith("org.testcontainers"))
                  || type.getDirectDependenciesFromSelf().stream()
                      .anyMatch(dependency ->
                          dependency
                              .getTargetClass()
                              .getPackageName()
                              .startsWith("org.testcontainers")));
}
