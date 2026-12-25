// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Tests that {@link DifferVersion} changes with each rule of a comparison: the BUILD file makes it
 * from the four packages here, so {@link Differ} may use no other package of the viewer. The test
 * does not see a constant of another package, because the compiler copies its value. The list of
 * packages is also in the BUILD file, and nothing compares the two.
 */
class DifferVersionTest {
  private static final String VIEWER = "dev.groknull.kludgeworks.eu.legislation.viewer";

  private static final List<String> IN_THE_DIGEST =
      Stream.of(Comparison.class, Content.class)
          .map(Class::getPackageName)
          .flatMap(module -> Stream.of(module, module + ".model"))
          .toList();

  @Test
  void theDigestHasEachPackageThatTheRulesUse() {
    var classes = new ClassFileImporter().importPackages(VIEWER);
    var reached = new HashSet<>(Set.of(classes.get(Differ.class)));
    var open = new ArrayDeque<>(reached);
    while (!open.isEmpty()) {
      var next = open.removeFirst();
      // A point gets its rules as beans, so the code names only the interface of a rule
      Stream.concat(
              next.getDirectDependenciesFromSelf().stream()
                  .map(dependency -> dependency.getTargetClass().getBaseComponentType()),
              next.getSubclasses().stream())
          .filter(type -> type.getPackageName().startsWith(VIEWER))
          .filter(reached::add)
          .forEach(open::addLast);
    }

    assertThat(reached).extracting(JavaClass::getPackageName).isSubsetOf(IN_THE_DIGEST);
    assertThat(reached).hasSizeGreaterThan(100);
  }
}
