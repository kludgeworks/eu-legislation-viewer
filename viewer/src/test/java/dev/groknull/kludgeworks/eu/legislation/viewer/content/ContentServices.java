// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.FilterType;
import org.springframework.stereotype.Service;

/**
 * Gives a plain test or a fixture the domain services of the content, from its rule book. The
 * context starts the first time that a test asks for a service.
 */
public final class ContentServices {
  private static final AnnotationConfigApplicationContext CONTEXT =
      new AnnotationConfigApplicationContext(Rules.class);

  private ContentServices() {}

  /** Returns the bean of type {@code service}. */
  public static <S> S get(Class<S> service) {
    return CONTEXT.getBean(service);
  }

  /** The configuration of the rules of the content, for a context of a different module. */
  @ComponentScan(
      basePackages = "dev.groknull.kludgeworks.eu.legislation.viewer.content",
      useDefaultFilters = false,
      includeFilters = @Filter(type = FilterType.ANNOTATION, classes = Service.class),
      excludeFilters = @Filter(type = FilterType.REGEX, pattern = ".*\\.application\\..*"))
  public static final class Rules {}
}
