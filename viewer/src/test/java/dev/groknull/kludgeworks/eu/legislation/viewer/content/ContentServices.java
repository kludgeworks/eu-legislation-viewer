// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.application.ContentConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Import;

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
  @Import(ContentConfiguration.class)
  public static final class Rules {}
}
