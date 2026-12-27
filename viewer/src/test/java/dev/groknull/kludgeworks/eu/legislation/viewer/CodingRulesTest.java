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
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.Location;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.lang.conditions.ArchConditions;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.ProductionClasses;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jmolecules.architecture.onion.simplified.DomainRing;
import org.jmolecules.ddd.annotation.Repository;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests how the application's code writes absence, how its tests are named, what a record of the
 * domain ring is, and which modules a test uses. Each rule is a test of its own:
 *
 * <ul>
 *   <li>A lookup that can find nothing returns an {@link Optional}.
 *   <li>A value that can be absent is {@code @Nullable}, so no field is an {@link Optional}. Record
 *       components are fields. ArchUnit cannot read {@code @Nullable}, because JSpecify's
 *       annotation is a type-use annotation.
 *   <li>No method or constructor takes an {@link Optional}. A parameter that can be absent is
 *       {@code @Nullable}, or the method has an overload without it.
 *   <li>A test class that starts a Spring context or a container has a name that ends in {@code
 *       IT}: {@code TEST_RUNS} in viewer/tests.bzl gives it its size and tags by that name.
 *   <li>A class with test methods ends in {@code Test} or {@code IT}. Other names are in no run.
 *   <li>A record of the domain ring is a value object, unless it is an event, an entity, holds an
 *       entity or a service, or holds mutable state.
 *   <li>A test uses another module only through its root package, or through a class of the other
 *       module's tests. It uses only modules that the code of its own module uses, directly or
 *       through others. It uses no test class of the root package: those test the whole
 *       application. A folder of the tests that is no module of the application, such as {@code
 *       testing}, is for all tests and uses no module. ArchUnit reads only compiled Java here, so
 *       these rules do not see Kotlin tests, constants that the compiler copies, and class names in
 *       strings.
 *   <li>A rule record copies its collections, in each ring.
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

  @Test
  void noTestUsesTheInsideOfAnotherModule() throws IOException {
    var tests = testClasses();
    classes()
        .should(
            new ArchCondition<JavaClass>("use only the root package of another module") {
              @Override
              public void check(JavaClass test, ConditionEvents events) {
                for (var dependency : test.getDirectDependenciesFromSelf()) {
                  var used = dependency.getTargetClass().getBaseComponentType();
                  if (isInsideAnotherModule(test, used) && !tests.contain(used.getName())) {
                    events.add(
                        SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                  }
                }
              }
            })
        .because("a module offers its root package, and its tests offer helpers")
        .check(tests);
  }

  @Test
  void noTestUsesAModuleThatItsModuleDoesNotUse() throws IOException {
    var modules =
        classes.stream()
            .map(CodingRulesTest::moduleOf)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    var used = new HashMap<String, Set<String>>();
    classes()
        .should(
            new ArchCondition<JavaClass>("use only the modules that the code of its module uses") {
              @Override
              public void check(JavaClass test, ConditionEvents events) {
                var own = moduleOf(test);
                if (own == null) {
                  return;
                }
                var allowed = used.computeIfAbsent(own, CodingRulesTest::modulesUsedBy);
                for (var dependency : test.getDirectDependenciesFromSelf()) {
                  var other = moduleOf(dependency.getTargetClass());
                  if (other != null
                      && !allowed.contains(other)
                      && !isSharedFolder(own, other, modules)) {
                    events.add(
                        SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                  }
                }
              }
            })
        .because("the tests of two modules that use each other are a circle")
        .check(testClasses());
  }

  @Test
  void noTestOfAModuleUsesATestOfTheRootPackage() throws IOException {
    var tests = testClasses();
    classes()
        .should(
            new ArchCondition<JavaClass>("use no test class of the root package") {
              @Override
              public void check(JavaClass test, ConditionEvents events) {
                if (moduleOf(test) == null) {
                  return;
                }
                for (var dependency : test.getDirectDependenciesFromSelf()) {
                  var used = dependency.getTargetClass().getBaseComponentType();
                  if (moduleOf(used) == null && tests.contain(used.getName())) {
                    events.add(
                        SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                  }
                }
              }
            })
        .because("the root package tests the whole application, so it uses every module")
        .check(tests);
  }

  /**
   * Returns whether {@code other} is a folder for all tests that a test of {@code own} may use. A
   * folder that is not one of {@code modules} is for all tests, but does not use another one.
   */
  private static boolean isSharedFolder(String own, String other, Set<String> modules) {
    return modules.contains(own) && !modules.contains(other);
  }

  /**
   * Returns the modules that the application's code of {@code module} uses, directly or through
   * other modules, and {@code module} itself.
   */
  private static Set<String> modulesUsedBy(String module) {
    var found = new HashSet<>(Set.of(module));
    var open = new ArrayDeque<>(found);
    while (!open.isEmpty()) {
      var next = open.removeFirst();
      classes.stream()
          .filter(type -> next.equals(moduleOf(type)))
          .flatMap(type -> type.getDirectDependenciesFromSelf().stream())
          .map(dependency -> moduleOf(dependency.getTargetClass()))
          .filter(Objects::nonNull)
          .filter(found::add)
          .forEach(open::addLast);
    }
    return found;
  }

  /** Returns the module that {@code type} is in, or null for the root package and other code. */
  private static @Nullable String moduleOf(JavaClass type) {
    var name = type.getBaseComponentType().getPackageName();
    var application = ViewerApplication.class.getPackageName() + ".";
    return name.startsWith(application)
        ? name.substring(application.length()).split("\\.", 2)[0]
        : null;
  }

  /** Returns whether {@code used} is in a package below the root package of another module. */
  private static boolean isInsideAnotherModule(JavaClass test, JavaClass used) {
    var own = moduleOf(test);
    var other = moduleOf(used);
    return own != null
        && other != null
        && !own.equals(other)
        && !used.getPackageName().equals(ViewerApplication.class.getPackageName() + "." + other);
  }

  /**
   * A record in a package with {@code @DomainRing} has {@code @ValueObject}, or it implements the
   * jMolecules type {@code ValueObject} (as each rule does), and its constructor copies each of its
   * collections. These records do not: a domain event, an entity or an aggregate, a record with a
   * field that holds an entity, an aggregate or a service, and a record with a field of mutable
   * state.
   */
  @Test
  void domainRecordsAreValueObjects() {
    classes()
        .that()
        .areAssignableTo(Record.class)
        .and(ARE_IN_THE_DOMAIN_RING)
        .and(DescribedPredicate.not(ARE_DOMAIN_EVENTS))
        .and(DescribedPredicate.not(ARE_ENTITIES))
        .and(DescribedPredicate.not(HOLD_AN_ENTITY_OR_A_SERVICE))
        .and(DescribedPredicate.not(HOLD_MUTABLE_STATE))
        .should(
            ArchConditions.<JavaClass>beAnnotatedWith(ValueObject.class)
                .or(ArchConditions.beAssignableTo(org.jmolecules.ddd.types.ValueObject.class)))
        .andShould(COPY_THEIR_COLLECTIONS)
        .because("an immutable record of the domain is a value object")
        .check(classes);
  }

  /**
   * A rule record in a package of each ring copies each collection in its constructor. The test of
   * the domain ring does not see a rule of {@code infra}.
   */
  @Test
  void rulesCopyTheirCollections() {
    classes()
        .that()
        .areAssignableTo(Record.class)
        .and()
        .areAssignableTo(Rule.class)
        .should(COPY_THEIR_COLLECTIONS)
        .because("a rule is a value: a caller cannot change its facts after it makes the rule")
        .check(classes);
  }

  // Names, not classes: the tests do not compile against jMolecules events
  private static final String EVENT = "org.jmolecules.event.annotation.DomainEvent";

  private static final List<String> ENTITY =
      List.of(
          "org.jmolecules.ddd.annotation.Entity", "org.jmolecules.ddd.annotation.AggregateRoot");

  private static final List<String> HELD =
      List.of(
          "org.jmolecules.ddd.annotation.Entity",
          "org.jmolecules.ddd.annotation.AggregateRoot",
          "org.jmolecules.ddd.annotation.Service",
          "org.springframework.stereotype.Service");

  /** A class of a package whose package-info has {@code @DomainRing}. */
  private static final DescribedPredicate<JavaClass> ARE_IN_THE_DOMAIN_RING =
      DescribedPredicate.describe(
          "are in a package with @DomainRing",
          type -> type.getPackage().isAnnotatedWith(DomainRing.class));

  private static final DescribedPredicate<JavaClass> ARE_DOMAIN_EVENTS =
      DescribedPredicate.describe("are domain events", type -> type.isAnnotatedWith(EVENT));

  private static final DescribedPredicate<JavaClass> ARE_ENTITIES =
      DescribedPredicate.describe(
          "are entities or aggregates", type -> ENTITY.stream().anyMatch(type::isAnnotatedWith));

  /**
   * A record with a field whose declared type, or a type argument of it, is an entity or a service.
   */
  private static final DescribedPredicate<JavaClass> HOLD_AN_ENTITY_OR_A_SERVICE =
      DescribedPredicate.describe(
          "hold an entity, an aggregate or a service",
          type ->
              instanceFields(type)
                  .flatMap(field -> field.getType().getAllInvolvedRawTypes().stream())
                  .anyMatch(held -> HELD.stream().anyMatch(held::isAnnotatedWith)));

  /**
   * A record with a field of type StringBuilder, an array, a collection class (not an interface),
   * or a class of the application whose state can change.
   */
  private static final DescribedPredicate<JavaClass> HOLD_MUTABLE_STATE =
      DescribedPredicate.describe(
          "hold mutable state", type -> instanceFields(type).anyMatch(CodingRulesTest::isMutable));

  /**
   * The canonical constructor of a record calls a method whose name starts with {@code copy} or
   * {@code unmodifiable} (List.copyOf, Collections.unmodifiableMap …) one time for each field whose
   * type is a Collection or a Map interface.
   */
  private static final ArchCondition<JavaClass> COPY_THEIR_COLLECTIONS =
      new ArchCondition<>("copy each collection in their constructor") {
        @Override
        public void check(JavaClass type, ConditionEvents events) {
          var collections =
              instanceFields(type)
                  .filter(field -> field.getRawType().isInterface())
                  .filter(field ->
                      field.getRawType().isAssignableTo(Collection.class)
                          || field.getRawType().isAssignableTo(Map.class))
                  .count();
          if (collections == 0) {
            return;
          }
          var fields =
              instanceFields(type).map(field -> field.getRawType().getName()).sorted().toList();
          var copies =
              type.getConstructors().stream()
                  .filter(constructor ->
                      constructor.getRawParameterTypes().stream()
                          .map(JavaClass::getName)
                          .sorted()
                          .toList()
                          .equals(fields))
                  .flatMap(constructor -> constructor.getMethodCallsFromSelf().stream())
                  .filter(call ->
                      call.getName().startsWith("copy")
                          || call.getName().startsWith("unmodifiable"))
                  .count();
          if (copies < collections) {
            events.add(
                SimpleConditionEvent.violated(
                    type,
                    type.getName()
                        + " copies "
                        + copies
                        + " of its "
                        + collections
                        + " collections in its constructor"));
          }
        }
      };

  /** The fields of a record's components: a static field is not state of the record. */
  private static Stream<JavaField> instanceFields(JavaClass type) {
    return type.getFields().stream()
        .filter(field -> !field.getModifiers().contains(JavaModifier.STATIC));
  }

  private static boolean isMutable(JavaField field) {
    return isMutableType(field.getRawType()) || changes(field.getRawType());
  }

  private static boolean isMutableType(JavaClass raw) {
    return raw.isArray()
        || raw.isEquivalentTo(StringBuilder.class)
        || (!raw.isInterface()
            && (raw.isAssignableTo(Collection.class) || raw.isAssignableTo(Map.class)));
  }

  /**
   * A class of the application, not a record, an enum or an interface, with a field that is not
   * final or whose type is mutable: for example a builder, or a class that counts or collects.
   */
  private static boolean changes(JavaClass type) {
    return type.getPackageName().startsWith(ViewerApplication.class.getPackageName())
        && !type.isRecord()
        && !type.isEnum()
        && !type.isInterface()
        && instanceFields(type)
            .anyMatch(field ->
                !field.getModifiers().contains(JavaModifier.FINAL)
                    || isMutableType(field.getRawType()));
  }

  /** The test classes, from their jars. The BUILD file gives the runfiles paths of the jars. */
  private static JavaClasses testClasses() throws IOException {
    var runfiles =
        Runfiles.preload().withSourceRepository(AutoBazelRepository_CodingRulesTest.NAME);
    var jars =
        Arrays.stream(System.getProperty("viewer.test-classes").split(" "))
            .filter(path -> path.endsWith(".jar"))
            .map(jar -> Path.of(runfiles.rlocation(jar)).toUri())
            .map(jar -> Location.of(URI.create("jar:" + jar + "!/")))
            .toList();
    return new ClassFileImporter().importLocations(jars);
  }

  /**
   * The BUILD file runs the *KnownBugs classes in their own suites, and VersionsRoundTrip by hand.
   */
  private static final DescribedPredicate<JavaClass> RUN_BY_THEIR_OWN_TARGET =
      DescribedPredicate.describe(
          "are run by a target of their own",
          type ->
              type.getSimpleName().endsWith("KnownBugs")
                  || type.getSimpleName().equals("VersionsRoundTrip"));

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
