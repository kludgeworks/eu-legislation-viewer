// SPDX-License-Identifier: MIT
package dev.kludgeworks.build.modulith;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.core.ApplicationModulesFactory;

/**
 * Gives a module test ({@code @ApplicationModuleTest}) the model of the modules without the classes
 * of the tests. Without it, the check of the modules at the start of a module test finds the
 * fixtures that a test of one module takes from another module.
 *
 * <p>{@code ApplicationModules.of} drops the classes of the tests with ArchUnit's {@code
 * DoNotIncludeTests}. That option knows only the folders of Maven, Gradle and IntelliJ, not the
 * test jars of Bazel, so this factory gives the same default for Bazel. Spring Modulith also reads
 * this factory for its model at run time, so a test context gets the same model.
 * META-INF/spring.factories of this library names it, and modulith_app adds the library to each
 * test library.
 *
 * <p>{@link ProductionClasses} finds a test library by the name that
 * tools/bzl/rules/spring_modulith.bzl gives it ({@code -test-classes}). If that name changes,
 * {@code ModularityTest} fails.
 */
@NullMarked
public final class ProductionModules implements ApplicationModulesFactory {

  /**
   * One instance for all calls. Spring Modulith keeps each model by its filter for the life of the
   * JVM, so a new filter for each call reads all the classes again and keeps one more model.
   */
  private static final ProductionClasses PRODUCTION_CLASSES = new ProductionClasses();

  @Override
  public ApplicationModules of(Class<?> application) {
    return ApplicationModules.of(application, PRODUCTION_CLASSES);
  }
}
