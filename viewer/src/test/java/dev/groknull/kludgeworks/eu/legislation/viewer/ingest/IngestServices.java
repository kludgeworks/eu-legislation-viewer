// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest;

import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.application.IngestRuleBook;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/**
 * Gives a plain test or a fixture the domain services of the ingest, from its rule book. The
 * context starts the first time that a test asks for a service.
 */
public final class IngestServices {
  private static final AnnotationConfigApplicationContext CONTEXT =
      new AnnotationConfigApplicationContext(IngestRuleBook.class);

  private IngestServices() {}

  /** Returns the bean of type {@code service}. */
  public static <S> S get(Class<S> service) {
    return CONTEXT.getBean(service);
  }
}
