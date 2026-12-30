// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import com.google.devtools.build.runfiles.AutoBazelRepository;
import com.google.devtools.build.runfiles.Runfiles;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAnnotation;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.Location;
import dev.kludgeworks.build.modulith.ProductionClasses;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * The classes that CodingRulesTest and TestKindsTest read, and what they ask of a test class. The
 * run keeps each import, because an import takes many seconds and much memory.
 */
@AutoBazelRepository
final class ImportedClasses {

  private ImportedClasses() {}

  /** The application's own code: its root package and its modules. */
  static JavaClasses production() {
    return Production.CLASSES;
  }

  /** The test classes, from their jars. The BUILD file gives the runfiles paths of the jars. */
  static JavaClasses tests() {
    return Jars.CLASSES;
  }

  private static final class Production {
    private static final JavaClasses CLASSES =
        new ClassFileImporter()
            .withImportOption(new ProductionClasses())
            .importPackages(ViewerApplication.class.getPackageName());
  }

  private static final class Jars {
    private static final JavaClasses CLASSES = importTests();

    private static JavaClasses importTests() {
      try {
        var runfiles =
            Runfiles.preload().withSourceRepository(AutoBazelRepository_ImportedClasses.NAME);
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
   * The test runs, in the order of viewer/tests.bzl, from {@code
   * /dev/kludgeworks/build/modulith/test-runs.json}, which modulith_app writes. A class is in the
   * first run of its place whose end it has.
   */
  static List<Run> runs() {
    return Runs.TABLE;
  }

  /**
   * One run of the table.
   *
   * @param place {@code module} for the runs of each module, {@code application} for the runs of
   *     the base package
   * @param classes the end of the names of the classes that the run takes
   * @param kinds the kinds in the run: each is an end of a name that ends in {@code classes}
   */
  record Run(String place, String name, String classes, List<String> kinds) {
    Run {
      kinds = List.copyOf(kinds);
    }
  }

  private static final class Runs {
    private static final List<Run> TABLE = read();

    private static List<Run> read() {
      try (var in =
          ImportedClasses.class.getResourceAsStream(
              "/dev/kludgeworks/build/modulith/test-runs.json")) {
        return JsonMapper.shared()
            .readValue(
                Objects.requireNonNull(in, "test-runs.json"), new TypeReference<List<Run>>() {});
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }
  }

  /** A class with a method that JUnit runs: @Test, @ParameterizedTest and the others. */
  static final DescribedPredicate<JavaClass> HAVE_TEST_METHODS =
      DescribedPredicate.describe(
          "have test methods",
          type ->
              type.getMethods().stream()
                  .anyMatch(method ->
                      method.isMetaAnnotatedWith(
                          "org.junit.platform.commons.annotation.Testable")));

  private static final DescribedPredicate<JavaAnnotation<?>> SPRING_TEST_OR_TESTCONTAINERS =
      DescribedPredicate.describe(
          "an annotation of Spring's test packages or of Testcontainers",
          annotation -> {
            var name = annotation.getRawType().getPackageName();
            return (name.startsWith("org.springframework.")
                    && (name.contains(".test.") || name.endsWith(".test")))
                || name.startsWith("org.testcontainers");
          });

  /**
   * A class with an annotation of Spring's test packages (@SpringBootTest, @WebMvcTest …) or of
   * Testcontainers, directly or through an annotation such as those of Kind, or that uses
   * Testcontainers.
   */
  static final DescribedPredicate<JavaClass> START_SPRING_OR_A_CONTAINER =
      DescribedPredicate.describe(
          "use a Spring test annotation or Testcontainers",
          type ->
              type.isAnnotatedWith(SPRING_TEST_OR_TESTCONTAINERS)
                  || type.isMetaAnnotatedWith(SPRING_TEST_OR_TESTCONTAINERS)
                  || type.getDirectDependenciesFromSelf().stream()
                      .anyMatch(dependency ->
                          dependency
                              .getTargetClass()
                              .getPackageName()
                              .startsWith("org.testcontainers")));
}
