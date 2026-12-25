// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Tests that {@link DifferVersion} changes with each rule of a comparison: the BUILD file makes it
 * from the packages of COMPARISON_PACKAGES, so {@link Differ} may use no other package of the
 * viewer. The test reads that list from the resource that the BUILD file makes of it. The test does
 * not see a constant of another package, because the compiler copies its value.
 */
class DifferVersionTest {
  private static final String VIEWER = "dev.groknull.kludgeworks.eu.legislation.viewer";

  @Test
  void theDigestHasEachPackageThatTheRulesUse() throws IOException {
    List<String> inTheDigest;
    try (var in = DifferVersionTest.class.getResourceAsStream("/differ-version.packages")) {
      assertThat(in)
          .as("the resource that the BUILD file makes of COMPARISON_PACKAGES")
          .isNotNull();
      inTheDigest =
          new String(in.readAllBytes(), StandardCharsets.UTF_8)
              .lines()
              .map(folder -> "dev.groknull.kludgeworks.eu.legislation." + folder.replace('/', '.'))
              .toList();
    }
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

    assertThat(reached).extracting(JavaClass::getPackageName).isSubsetOf(inTheDigest);
    assertThat(reached).hasSizeGreaterThan(100);
  }
}
