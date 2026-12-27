// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import static dev.groknull.kludgeworks.eu.legislation.viewer.TestClasses.HAVE_TEST_METHODS;
import static dev.groknull.kludgeworks.eu.legislation.viewer.TestClasses.START_SPRING_OR_A_CONTAINER;
import static java.util.function.Predicate.not;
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
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * Tests that each test class is of one kind, and that its kind agrees with what it starts. The runs
 * of viewer/tests.bzl give a class its run, size, tags and kind by the end of its name. This test
 * reads the kinds from the table of the runs, {@code /build/modulith/test-runs.tsv}.
 *
 * <p>Each rule reads a legacy list of the classes that break it today: the lines {@code <rule>
 * <class below the root package>} of {@code /kinds/<module>.txt}, or of {@code others.txt} for a
 * module without a list. A class on the list passes. A line whose class does not break the rule
 * fails, so a line can go and a wrong line cannot stay. Do not add a line: change the class. A
 * failure has one line for each wrong class or list line: the class, what is wrong, what to do.
 */
class TestKindsTest {

  private static final String ROOT = ViewerApplication.class.getPackageName();

  /**
   * They run by a target of their own, which no run of the table is: the packaged jar as a process,
   * and the round trip of the versions by hand.
   */
  private static final Set<String> OWN_TARGET =
      Set.of("ViewerJarIT", "content.model.VersionsRoundTrip");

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

  /** What a class of each kind starts, and where it is, with the words for it. */
  private static final Map<String, Agreement> AGREES =
      Map.of(
          "ModuleIT",
          new Agreement(
              "@ApplicationModuleTest(mode = ALL_DEPENDENCIES) and no @SpringBootTest",
              type -> "ALL_DEPENDENCIES".equals(moduleMode(type)) && !has(type, "SpringBootTest")),
          "AdapterIT",
          new Agreement(
              "a package infra, a container, and no @WebMvcTest or @ApplicationModuleTest",
              type ->
                  ("." + type.getPackageName() + ".").contains(".infra.")
                      && startsAContainer(type)
                      && !has(type, "WebMvcTest", "ApplicationModuleTest")),
          "ControllerIT",
          new Agreement(
              "@WebMvcTest and no container",
              type -> has(type, "WebMvcTest") && !startsAContainer(type)),
          "ApplicationIT",
          new Agreement(
              "@SpringBootTest, in the root package",
              type -> has(type, "SpringBootTest") && type.getPackageName().equals(ROOT)),
          "ApiDocumentationIT",
          new Agreement(
              "@SpringBootTest and @AutoConfigureMockMvc",
              type -> has(type, "SpringBootTest") && has(type, "AutoConfigureMockMvc")));

  private record Agreement(String asks, Predicate<JavaClass> holds) {}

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
        testClasses().filter(HAVE_TEST_METHODS).filter(type -> !OWN_TARGET.contains(name(type))),
        type ->
            when(
                kind(type).isEmpty(),
                "%s has no kind: end its name in one of %s (see viewer/src/test/README.md)."
                    .formatted(
                        name(type),
                        runs(type)
                            .flatMap(run -> run.kinds().stream())
                            .collect(Collectors.joining(", ")))));
  }

  @Test
  void kindAgrees() {
    var kinds = TestClasses.runs().stream().flatMap(run -> run.kinds().stream()).toList();
    assertNone(
        AGREES.keySet().stream()
            .filter(not(kinds::contains))
            .sorted()
            .map(key ->
                ("AGREES has %s, which is no kind of /build/modulith/test-runs.tsv: delete the"
                        + " entry, or add the kind to a run in viewer/tests.bzl.")
                    .formatted(key))
            .toList());
    check(
        "kindAgrees",
        testClasses()
            .filter(type -> !REAL_SERVER.contains(name(type)) && AGREES.containsKey(kind(type))),
        type -> {
          var agreement = Objects.requireNonNull(AGREES.get(kind(type)));
          return when(
              !agreement.holds().test(type),
              ("%1$s is a %2$s but has %3$s: a %2$s has %4$s. Change the class, or give it the"
                      + " name of the kind that it is.")
                  .formatted(name(type), kind(type), what(type), agreement.asks()));
        });
  }

  @Test
  void onlyEdgesMocked() {
    check(
        "onlyEdgesMocked",
        testClasses()
            .filter(type -> Set.of("ModuleIT", "AdapterIT", "ApplicationIT").contains(kind(type))),
        type ->
            doubles(type)
                .filter(doubled ->
                    doubled.getName().startsWith(ROOT + ".")
                        && !TestClasses.tests().contain(doubled.getName())
                        && !MAY_BE_MOCKED.contains(name(doubled)))
                .map(TestKindsTest::name)
                .distinct()
                .map(doubled ->
                    """
                    %s mocks %s: a ModuleIT, AdapterIT or ApplicationIT \
                    may mock only the edges of the system (%s). Use the real bean; if %s is a new \
                    edge to an external system, add it to MAY_BE_MOCKED with the reason.\
                    """
                        .formatted(
                            name(type),
                            doubled,
                            String.join(", ", new TreeSet<>(MAY_BE_MOCKED)),
                            doubled))
                .toList());
  }

  @Test
  void domainTestsStartNothing() {
    check(
        "domainTestsStartNothing",
        testClasses().filter(HAVE_TEST_METHODS).filter(START_SPRING_OR_A_CONTAINER),
        type ->
            when(
                !type.getSimpleName().endsWith("IT"),
                ("%s ends in Test but starts Spring or a container: a domain test starts nothing."
                        + " Give it the name of the kind that it is, or remove what it starts.")
                    .formatted(name(type))));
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
        type ->
            when(
                names.contains(kebab(type.getSimpleName().replaceFirst("Test$", ""))),
                ("%s has the name of the rule or feature %s: a business rule"
                        + " has its tests only in its feature. Move its checks to examples of the"
                        + " feature, or give the class the name of what it tests.")
                    .formatted(name(type), kebab(type.getSimpleName().replaceFirst("Test$", "")))));
  }

  @Test
  void theListsNameARuleAndAClass() {
    var lines = lines();
    assertNone(
        IntStream.range(0, lines.size())
            .mapToObj(i -> {
              var parts = lines.get(i).split(" ", -1);
              var fault =
                  lines.subList(0, i).contains(lines.get(i))
                      ? "it is there two times; delete one of them"
                      : parts.length != 3
                          ? "it is not '<rule> <class>'; correct the line"
                          : !RULES.contains(parts[1])
                              ? "no such rule; delete the line"
                              : !TestClasses.tests().contain(ROOT + "." + parts[2])
                                  ? "no such class; delete the line"
                                  : !parts[0].equals(listOf(parts[2]))
                                      ? "move the line to kinds/" + listOf(parts[2]) + ".txt"
                                      : "";
              return fault.isEmpty() ? "" : listLine(lines.get(i)) + ": " + fault + ".";
            })
            .filter(not(String::isEmpty))
            .toList());
  }

  /** Compares the classes that break {@code rule}, which have faults, with the lines for it. */
  private static void check(
      String rule, Stream<JavaClass> classes, Function<JavaClass, List<String>> faults) {
    var broken = new TreeMap<String, List<String>>();
    classes.forEach(type -> broken.put(rule + " " + name(type), faults.apply(type)));
    broken.values().removeIf(List::isEmpty);
    var listed =
        lines().stream().filter(line -> line.split(" ", 2)[1].startsWith(rule + " ")).toList();
    var stale =
        listed.stream()
            .filter(line -> !broken.containsKey(line.split(" ", 2)[1]))
            .map(line -> listLine(line) + ": the class no longer breaks the rule; delete the line.")
            .collect(Collectors.toCollection(ArrayList::new));
    listed.forEach(line -> broken.remove(line.split(" ", 2)[1]));
    broken.values().forEach(stale::addAll);
    assertNone(stale);
  }

  private static List<String> when(boolean breaks, String fault) {
    return breaks ? List.of(fault) : List.of();
  }

  /** Fails with the faults, one on each line, and nothing before them. */
  private static void assertNone(List<String> faults) {
    assertThat(faults).withFailMessage("%s", String.join("\n", faults)).isEmpty();
  }

  private static String listLine(String line) {
    var parts = line.split(" ", 2);
    return "line '%s' in kinds/%s.txt".formatted(parts[1], parts[0]);
  }

  /** The annotations of the kinds that a class has, whether it starts a container, and where. */
  private static String what(JavaClass type) {
    var has =
        Stream.of("SpringBootTest", "WebMvcTest", "AutoConfigureMockMvc")
            .filter(annotation -> has(type, annotation))
            .map(annotation -> "@" + annotation)
            .collect(Collectors.toCollection(ArrayList::new));
    if (has(type, "ApplicationModuleTest")) {
      has.add("@ApplicationModuleTest(mode = %s)".formatted(moduleMode(type)));
    }
    has.add(startsAContainer(type) ? "a container" : "no container");
    return String.join(", ", has) + ", in the package " + type.getPackageName();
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

  /**
   * The kind of a class: the end of its name among the kinds of the first run of its place that
   * takes it, or "" for none.
   */
  private static String kind(JavaClass type) {
    var simple = type.getSimpleName();
    return runs(type)
        .filter(run -> simple.endsWith(run.classes()))
        .findFirst()
        .flatMap(run -> run.kinds().stream().filter(simple::endsWith).findFirst())
        .orElse("");
  }

  /** The runs of the place of a class: the base package, or a module. */
  private static Stream<TestClasses.Run> runs(JavaClass type) {
    var place = type.getPackageName().equals(ROOT) ? "application" : "module";
    return TestClasses.runs().stream().filter(run -> run.place().equals(place));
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
