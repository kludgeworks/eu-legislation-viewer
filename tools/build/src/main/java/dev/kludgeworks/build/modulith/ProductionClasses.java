// SPDX-License-Identifier: MIT
package dev.kludgeworks.build.modulith;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.importer.Location;
import org.jspecify.annotations.NullMarked;

/**
 * Includes the application's own classes, not the classes of its tests, in Spring Modulith's model
 * of the modules. The viewer's {@code ModularityTest}, {@code CodingRulesTest} and {@code
 * ModuleDocumentation} use it, and so does {@link ProductionModules} for the module tests.
 *
 * <p>ArchUnit's {@code DoNotIncludeTests} does the same for the output folders of Maven and Gradle.
 * This class does it for Bazel, which puts the classes of a test in a jar built from {@code
 * src/test/java}. The name of the jar of a test library ends in {@code -test-classes.jar}, which
 * modulith_app (tools/bzl/rules/spring_modulith.bzl) gives it: if that name changes, {@code
 * ModularityTest} fails. If the test classes were included, the fixtures of whole-application tests
 * in the main package would make that package depend on the modules that depend on it.
 */
@NullMarked
public final class ProductionClasses implements ImportOption {

  @Override
  public boolean includes(Location location) {
    var path = inRunfiles(location.asURI().toString());
    return !path.contains("/src/test/") && !path.contains("-test-classes.jar");
  }

  // The runfiles folder of a test has the test's own path in its name, src/test included. Where the
  // runfiles are copies and not links (remote execution), only the path inside the folder counts.
  private static String inRunfiles(String path) {
    var start = path.lastIndexOf(".runfiles/");
    return start < 0 ? path : path.substring(start);
  }
}
