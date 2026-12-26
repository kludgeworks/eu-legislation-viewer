// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/**
 * Gives a test the beans that read Cellar's answers. One context, from the rule book of the
 * catalogue and those beans, starts the first time that a test asks for one.
 */
final class CellarReading {
  private CellarReading() {}

  /** Returns the bean that makes an act from Cellar's answers. */
  static CellarActAssembler assembler() {
    return Context.CONTEXT.getBean(CellarActAssembler.class);
  }

  /** Returns the bean that reads the dates of acts. */
  static CellarDates dates() {
    return Context.CONTEXT.getBean(CellarDates.class);
  }

  /** Returns the bean that reads the amendments of an act. */
  static CellarAmendments amendments() {
    return Context.CONTEXT.getBean(CellarAmendments.class);
  }

  private static final class Context {
    static final AnnotationConfigApplicationContext CONTEXT =
        new AnnotationConfigApplicationContext(
            CatalogueConfiguration.class,
            CellarDates.class,
            CellarAmendments.class,
            CellarActAssembler.class);
  }
}
