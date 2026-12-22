// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueRuleBook;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/**
 * Gives a test the bean that makes an act from Cellar's answers. One context, from the rule book of
 * the catalogue and that bean, starts the first time that a test asks for it.
 */
final class CellarReading {
  private CellarReading() {}

  /** Returns the bean that makes an act from Cellar's answers. */
  static CellarActAssembler assembler() {
    return Context.CONTEXT.getBean(CellarActAssembler.class);
  }

  private static final class Context {
    static final AnnotationConfigApplicationContext CONTEXT =
        new AnnotationConfigApplicationContext(CatalogueRuleBook.class, CellarActAssembler.class);
  }
}
