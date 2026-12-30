// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Tests that {@link DifferVersion} changes with each rule of a comparison: {@link Differ} may use
 * only the packages of the viewer that the BUILD file makes the version from. The test does not see
 * a constant of another package, because the compiler copies its value.
 */
class DifferVersionTest {
  private static final String LEGISLATION = "dev.groknull.kludgeworks.eu.legislation.";
  private static final String VIEWER = LEGISLATION + "viewer";

  /** The packages of the digest, from the BUILD file. */
  private static final List<String> IN_THE_DIGEST =
      Arrays.stream(System.getProperty("viewer.comparison-packages").split(","))
          .map(folder -> LEGISLATION + folder.replace('/', '.'))
          .toList();

  @Test
  void theDigestHasEachPackageThatTheRulesUse() {
    var reached = reachedFromDiffer();

    assertThat(reached).extracting(JavaClass::getPackageName).isSubsetOf(IN_THE_DIGEST);
    assertThat(reached).hasSizeGreaterThan(100);
  }

  /** Returns the classes of the viewer that the {@link Differ} can reach. */
  private static Set<JavaClass> reachedFromDiffer() {
    var classes = new ClassFileImporter().importPackages(VIEWER);
    var reached = new HashSet<>(Set.of(classes.get(Differ.class)));
    var open = new ArrayDeque<>(reached);
    while (!open.isEmpty()) {
      var next = open.removeFirst();
      // The code can name only the interface of a type that it uses. It makes each rule by its own
      // name, and the subclasses of the contract Rule are the rules of all modules.
      Stream.concat(
              next.getDirectDependenciesFromSelf().stream()
                  .map(dependency -> dependency.getTargetClass().getBaseComponentType()),
              next.isEquivalentTo(Rule.class) ? Stream.empty() : next.getSubclasses().stream())
          .filter(type -> type.getPackageName().startsWith(VIEWER))
          .filter(reached::add)
          .forEach(open::addLast);
    }
    return reached;
  }
}
