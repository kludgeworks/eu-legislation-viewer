// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueRuleBook;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application.ComparisonRuleBook;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.application.ContentRuleBook;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.application.IngestRuleBook;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Import;

/**
 * Gives a plain test or a fixture the domain services of a module, from the rule books of that
 * module. Each module has one context, which starts the first time that a test asks for it.
 */
public final class RuleBooks {
  private RuleBooks() {}

  /** Returns the bean of type {@code service} from the rule book of the catalogue. */
  public static <S> S catalogue(Class<S> service) {
    return Catalogue.CONTEXT.getBean(service);
  }

  /**
   * Returns the bean of type {@code service} from the rule books of the comparison, the catalogue
   * and the content.
   */
  public static <S> S comparison(Class<S> service) {
    return Comparison.CONTEXT.getBean(service);
  }

  /** Returns the bean of type {@code service} from the rule book of the content. */
  public static <S> S content(Class<S> service) {
    return Content.CONTEXT.getBean(service);
  }

  /** Returns the bean of type {@code service} from the rule book of the ingest. */
  public static <S> S ingest(Class<S> service) {
    return Ingest.CONTEXT.getBean(service);
  }

  /** The rule books of the rules of the comparison: its own, the catalogue's and the content's. */
  @Import({ComparisonRuleBook.class, CatalogueRuleBook.class, ContentRuleBook.class})
  public static final class OfTheComparison {}

  private static final class Catalogue {
    static final AnnotationConfigApplicationContext CONTEXT =
        new AnnotationConfigApplicationContext(CatalogueRuleBook.class);
  }

  private static final class Comparison {
    static final AnnotationConfigApplicationContext CONTEXT =
        new AnnotationConfigApplicationContext(OfTheComparison.class);
  }

  private static final class Content {
    static final AnnotationConfigApplicationContext CONTEXT =
        new AnnotationConfigApplicationContext(ContentRuleBook.class);
  }

  private static final class Ingest {
    static final AnnotationConfigApplicationContext CONTEXT =
        new AnnotationConfigApplicationContext(IngestRuleBook.class);
  }
}
