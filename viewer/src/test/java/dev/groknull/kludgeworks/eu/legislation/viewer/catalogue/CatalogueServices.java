// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Import;

/**
 * Gives a plain test or a fixture the domain services of the catalogue, from its rule book. The
 * context starts the first time that a test asks for a service.
 */
public final class CatalogueServices {
  private static final AnnotationConfigApplicationContext CONTEXT =
      new AnnotationConfigApplicationContext(Rules.class);

  private CatalogueServices() {}

  /** Returns the bean of type {@code service}. */
  public static <S> S get(Class<S> service) {
    return CONTEXT.getBean(service);
  }

  /** The configuration of the rules of the catalogue, for a context of a different module. */
  @Import(CatalogueConfiguration.class)
  public static final class Rules {}
}
