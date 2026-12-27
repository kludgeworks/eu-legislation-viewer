// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.testing;

import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.core.ApplicationModulesFactory;

/**
 * Gives a module test ({@code @ApplicationModuleTest}) the model of the modules without the classes
 * of the tests. Without it, the check of the modules at the start of a module test finds the
 * fixtures that a test of one module takes from another module.
 */
public final class ProductionModules implements ApplicationModulesFactory {

  @Override
  public ApplicationModules of(Class<?> application) {
    return ApplicationModules.of(application, new ProductionClasses());
  }
}
