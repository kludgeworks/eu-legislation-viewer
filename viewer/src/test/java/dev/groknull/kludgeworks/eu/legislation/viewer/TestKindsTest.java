// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import static dev.groknull.kludgeworks.eu.legislation.viewer.TestClasses.HAVE_TEST_METHODS;
import static dev.groknull.kludgeworks.eu.legislation.viewer.TestClasses.RUN_BY_THEIR_OWN_TARGET;
import static dev.groknull.kludgeworks.eu.legislation.viewer.TestClasses.START_SPRING_OR_A_CONTAINER;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaEnumConstant;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.ReferencedClassObject;
import com.tngtech.archunit.core.domain.properties.HasAnnotations;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * Tests that each test class is of one kind, and that its kind agrees with what it starts. {@code
 * TEST_RUNS} in viewer/tests.bzl gives a class its run, size and tags by the end of its name.
 *
 * <p>Each rule reads a legacy list of the classes that break it today: the lines {@code <rule>
 * <class below the root package>} of {@code /kinds/<module>.txt}, or of {@code others.txt} for a
 * module without a list. A class on the list passes. A line whose class does not break the rule
 * fails, so a line can go and a wrong line cannot stay. Do not add a line: change the class.
 */
class TestKindsTest {

  private static final String ROOT = ViewerApplication.class.getPackageName();

  private static final List<String> KINDS =
      List.of(
          "Test", "ModuleIT", "AdapterIT", "ControllerIT", "ApplicationIT", "ApiDocumentationIT");

  /** The packaged-jar check: it starts the shipped jar as a process, by a target of its own. */
  private static final String PACKAGED_JAR = "ViewerJarIT";

  /** They start a real server, because only a real Tomcat shows the encoded slash. */
  private static final Set<String> REAL_SERVER =
      Set.of(
          "catalogue.web.ApiSlashCelexControllerIT",
          "comparison.web.ApiSlashCelexComparisonControllerIT");

  /**
   * The types of the application that a ModuleIT, an AdapterIT or an ApplicationIT may replace with
   * a Mockito mock or spy: the edges of the system.
   */
  private static final Set<String> MAY_BE_MOCKED =
      Set.of(
          "cellar.Sparql",
          "image.application.SourceFetcher",
          "ingest.infra.FormexSource",
          "catalogue.Today");

  /** What a class of each kind starts, and where it is. */
  private static final Map<String, Predicate<JavaClass>> AGREES =
      Map.of(
          "ModuleIT",
          type -> "ALL_DEPENDENCIES".equals(moduleMode(type)) && !has(type, "SpringBootTest"),
          "AdapterIT",
          type ->
              ("." + type.getPackageName() + ".").contains(".infra.")
                  && startsAContainer(type)
                  && !has(type, "WebMvcTest", "ApplicationModuleTest"),
          "ControllerIT",
          type -> has(type, "WebMvcTest") && !startsAContainer(type),
          "ApplicationIT",
          type -> has(type, "SpringBootTest") && type.getPackageName().equals(ROOT),
          "ApiDocumentationIT",
          type -> has(type, "SpringBootTest") && has(type, "AutoConfigureMockMvc"));

  private static final List<String> RULES =
      List.of(
          "oneKind",
          "kindAgrees",
          "onlyEdgesMocked",
          "domainTestsStartNothing",
          "notNamedAfterARule");

  private static final List<String> LISTS = List.of("catalogue", "comparison", "others");

  @Test
  void oneKind() {
    check(
        "oneKind",
        testClasses()
            .filter(HAVE_TEST_METHODS)
            .filter(RUN_BY_THEIR_OWN_TARGET.negate())
            .filter(type -> !type.getSimpleName().equals(PACKAGED_JAR)),
        type -> kind(type).isEmpty());
  }

  @Test
  void kindAgrees() {
    check(
        "kindAgrees",
        testClasses().filter(type -> !REAL_SERVER.contains(name(type))),
        type -> !AGREES.getOrDefault(kind(type), any -> true).test(type));
  }

  @Test
  void onlyEdgesMocked() {
    check(
        "onlyEdgesMocked",
        testClasses()
            .filter(type -> Set.of("ModuleIT", "AdapterIT", "ApplicationIT").contains(kind(type))),
        type ->
            doubles(type)
                .anyMatch(doubled ->
                    doubled.getName().startsWith(ROOT + ".")
                        && !TestClasses.tests().contain(doubled.getName())
                        && !MAY_BE_MOCKED.contains(name(doubled))));
  }

  @Test
  void domainTestsStartNothing() {
    check(
        "domainTestsStartNothing",
        testClasses().filter(HAVE_TEST_METHODS).filter(START_SPRING_OR_A_CONTAINER),
        type -> !type.getSimpleName().endsWith("IT"));
  }

  /** The examples of a feature test its rules, so no test class has the name of one. */
  @Test
  void notNamedAfterARule() throws IOException {
    var features =
        new PathMatchingResourcePatternResolver().getResources("classpath*:rules/**/*.feature");
    assertThat(features).as("the features of /rules").isNotEmpty();
    var names =
        Stream.concat(
                Arrays.stream(features)
                    .map(feature ->
                        Objects.requireNonNull(feature.getFilename()).replace(".feature", "")),
                TestClasses.production().stream()
                    .filter(type -> type.isRecord() && type.isAssignableTo(Rule.class))
                    .map(type -> kebab(type.getSimpleName().replaceFirst("Rule$", ""))))
            .collect(Collectors.toSet());
    check(
        "notNamedAfterARule",
        testClasses().filter(type -> type.getSimpleName().endsWith("Test")),
        type -> names.contains(kebab(type.getSimpleName().replaceFirst("Test$", ""))));
  }

  @Test
  void theListsNameARuleAndAClass() {
    assertThat(lines()).as("lines that are there two times").doesNotHaveDuplicates();
    assertThat(lines())
        .as("lines that name no rule, no test class, or a class of another list")
        .filteredOn(line -> {
          var parts = line.split(" ", -1);
          return parts.length != 3
              || !RULES.contains(parts[1])
              || !TestClasses.tests().contain(ROOT + "." + parts[2])
              || !parts[0].equals(listOf(parts[2]));
        })
        .isEmpty();
  }

  /** Compares the classes that break {@code rule} with the lines of the lists for it. */
  private static void check(String rule, Stream<JavaClass> classes, Predicate<JavaClass> breaks) {
    var broken = classes.filter(breaks).map(type -> rule + " " + name(type)).sorted().toList();
    var listed =
        lines().stream()
            .map(line -> line.split(" ", 2)[1])
            .filter(line -> line.startsWith(rule + " "))
            .toList();
    assertThat(listed)
        .as("lines of /kinds/ whose class does not break the rule: delete them")
        .filteredOn(line -> !broken.contains(line))
        .isEmpty();
    assertThat(broken)
        .as("classes that break the rule: change them")
        .filteredOn(line -> !listed.contains(line))
        .isEmpty();
  }

  /** Each line of the lists, after the name of its list: {@code catalogue oneKind catalogue.X}. */
  private static List<String> lines() {
    var lines = new ArrayList<String>();
    for (var list : LISTS) {
      try (var in = TestKindsTest.class.getResourceAsStream("/kinds/" + list + ".txt")) {
        new String(Objects.requireNonNull(in, list).readAllBytes(), StandardCharsets.UTF_8)
            .lines()
            .filter(line -> !line.isBlank() && !line.startsWith("#"))
            .forEach(line -> lines.add(list + " " + line.strip()));
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }
    return lines;
  }

  private static String listOf(String type) {
    var module = type.split("\\.", 2)[0];
    return LISTS.contains(module) ? module : "others";
  }

  /** The top-level test classes of the application. */
  private static Stream<JavaClass> testClasses() {
    return TestClasses.tests().stream()
        .filter(JavaClass::isTopLevelClass)
        .filter(type -> type.getPackageName().startsWith(ROOT));
  }

  /** The kind of a class from the end of its name, or "" for none. */
  private static String kind(JavaClass type) {
    return KINDS.stream().filter(type.getSimpleName()::endsWith).findFirst().orElse("");
  }

  /** A class that uses Testcontainers, or the configurations of the tests that start containers. */
  private static boolean startsAContainer(JavaClass type) {
    return type.getDirectDependenciesFromSelf().stream()
        .map(dependency -> dependency.getTargetClass().getName())
        .anyMatch(name ->
            name.startsWith("org.testcontainers")
                || name.endsWith(".TestcontainersConfiguration")
                || name.endsWith(".ObservabilityContainers"));
  }

  /**
   * The types that a class or its nested classes replace with a Mockito double. A call to {@code
   * mock} or {@code spy} doubles the class literal on its line.
   */
  private static Stream<JavaClass> doubles(JavaClass type) {
    var classes =
        TestClasses.tests().stream()
            .filter(
                nested -> nested.equals(type) || nested.getName().startsWith(type.getName() + "$"))
            .toList();
    var fields =
        classes.stream()
            .flatMap(nested -> nested.getFields().stream())
            .filter(field -> has(field, "MockitoBean", "MockitoSpyBean"))
            .map(JavaField::getRawType);
    var annotations =
        classes.stream()
            .flatMap(nested -> nested.getAnnotations().stream())
            .filter(annotation -> annotation.getRawType().getSimpleName().startsWith("Mockito"))
            .flatMap(annotation -> annotation.get("types").stream())
            .flatMap(types -> Arrays.stream((JavaClass[]) types));
    var calls =
        classes.stream()
            .flatMap(nested -> nested.getMethodCallsFromSelf().stream())
            .filter(call -> call.getTargetOwner().getName().equals("org.mockito.Mockito"))
            .filter(call -> Set.of("mock", "spy").contains(call.getName()))
            .flatMap(call ->
                call.getOrigin().getReferencedClassObjects().stream()
                    .filter(literal -> literal.getLineNumber() == call.getLineNumber()))
            .map(ReferencedClassObject::getRawType);
    return Stream.concat(fields, Stream.concat(annotations, calls));
  }

  private static String moduleMode(JavaClass type) {
    return type.tryGetAnnotationOfType("org.springframework.modulith.test.ApplicationModuleTest")
        .flatMap(annotation -> annotation.get("mode"))
        .map(mode -> ((JavaEnumConstant) mode).name())
        .orElse("");
  }

  /** Whether the class or field has one of the annotations, named without their package. */
  private static boolean has(HasAnnotations<?> owner, String... names) {
    return owner.getAnnotations().stream()
        .anyMatch(annotation -> List.of(names).contains(annotation.getRawType().getSimpleName()));
  }

  private static String name(JavaClass type) {
    return type.getName().substring(ROOT.length() + 1);
  }

  private static String kebab(String name) {
    return String.join("-", name.split("(?<=.)(?=\\p{Upper})")).toLowerCase(Locale.ROOT);
  }
}
