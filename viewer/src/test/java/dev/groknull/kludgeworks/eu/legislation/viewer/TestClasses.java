// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import com.google.devtools.build.runfiles.AutoBazelRepository;
import com.google.devtools.build.runfiles.Runfiles;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.ProductionClasses;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * The classes that CodingRulesTest and TestKindsTest read, and what they ask of a test class. The
 * run keeps each import, because an import takes many seconds and much memory.
 */
@AutoBazelRepository
final class TestClasses {

  private TestClasses() {}

  /** The application's own code: its root package and its modules. */
  static JavaClasses production() {
    return Production.CLASSES;
  }

  /** The test classes, from their jars. The BUILD file gives the runfiles paths of the jars. */
  static JavaClasses tests() {
    return Tests.CLASSES;
  }

  private static final class Production {
    private static final JavaClasses CLASSES =
        new ClassFileImporter()
            .withImportOption(new ProductionClasses())
            .importPackages(ViewerApplication.class.getPackageName());
  }

  private static final class Tests {
    private static final JavaClasses CLASSES = importTests();

    private static JavaClasses importTests() {
      try {
        var runfiles =
            Runfiles.preload().withSourceRepository(AutoBazelRepository_TestClasses.NAME);
        var jars =
            Arrays.stream(System.getProperty("viewer.test-classes").split(" "))
                .filter(path -> path.endsWith(".jar"))
                .map(jar -> Path.of(runfiles.rlocation(jar)).toUri())
                .map(jar -> Location.of(URI.create("jar:" + jar + "!/")))
                .toList();
        return new ClassFileImporter().importLocations(jars);
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }
  }

  /**
   * The BUILD file runs the *Rules and *KnownBugs classes in their own suites, and
   * VersionsRoundTrip by hand.
   */
  static final DescribedPredicate<JavaClass> RUN_BY_THEIR_OWN_TARGET =
      DescribedPredicate.describe(
          "are run by a target of their own",
          type ->
              type.getSimpleName().endsWith("Rules")
                  || type.getSimpleName().endsWith("KnownBugs")
                  || type.getSimpleName().equals("VersionsRoundTrip"));

  /** A class with a method that JUnit runs: @Test, @ParameterizedTest and the others. */
  static final DescribedPredicate<JavaClass> HAVE_TEST_METHODS =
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
  static final DescribedPredicate<JavaClass> START_SPRING_OR_A_CONTAINER =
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
