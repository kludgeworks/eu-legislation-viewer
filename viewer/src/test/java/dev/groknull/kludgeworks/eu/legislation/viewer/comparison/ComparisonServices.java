// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application.ComparisonConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.ContentServices;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Import;

/**
 * Gives a plain test or a fixture the domain services of the comparison, from the rule books of the
 * comparison, the catalogue and the content. The context starts the first time that a test asks for
 * a service.
 */
public final class ComparisonServices {
  private static final AnnotationConfigApplicationContext CONTEXT =
      new AnnotationConfigApplicationContext(Rules.class);

  private ComparisonServices() {}

  /** Returns the bean of type {@code service}. */
  public static <S> S get(Class<S> service) {
    return CONTEXT.getBean(service);
  }

  /** The configuration of the rules of the comparison, with the rules that they need. */
  @Import({ComparisonConfiguration.class, CatalogueServices.Rules.class, ContentServices.Rules.class})
  public static final class Rules {}
}
