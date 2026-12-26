// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.FilterType;
import org.springframework.stereotype.Service;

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

  /**
   * The rule book of the catalogue: a bean of each domain service of the module. The application
   * does not use it, because its own scan finds the same services. The application services are
   * also {@code @Service}, but they need infrastructure, so a rule book leaves them out.
   */
  @ComponentScan(
      basePackages = "dev.groknull.kludgeworks.eu.legislation.viewer.catalogue",
      useDefaultFilters = false,
      includeFilters = @Filter(type = FilterType.ANNOTATION, classes = Service.class),
      excludeFilters = @Filter(type = FilterType.REGEX, pattern = ".*\\.application\\..*"))
  public static final class Rules {}
}
