// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

/**
 * The rule book of the comparison: it makes a bean of each rule and of each domain service of the
 * module. A rule class has no Spring stereotype.
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(
    basePackageClasses = ComparisonRuleBook.class,
    useDefaultFilters = false,
    includeFilters = {
      @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = Rule.class),
      @Filter(type = FilterType.ANNOTATION, classes = Service.class)
    })
public class ComparisonRuleBook {

  /**
   * Returns the domain service of type {@code service} of the package {@code comparison.model}, for
   * its static code that does not get it by injection. One context, made one time, holds the
   * services. It has no service of a different module.
   */
  public static <S> S seam(Class<S> service) {
    return Seam.CONTEXT.getBean(service);
  }

  /**
   * The rules and the domain services of the package {@code comparison.model}, which need no other
   * module, and the rules outside it that it asks. It has no stereotype, so that the scan of the
   * application does not find it.
   */
  @ComponentScan(
      basePackageClasses = Differ.class,
      useDefaultFilters = false,
      includeFilters = {
        @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = Rule.class),
        @Filter(type = FilterType.ANNOTATION, classes = Service.class)
      })
  @ComponentScan(
      basePackageClasses = ComparisonRuleBook.class,
      useDefaultFilters = false,
      includeFilters =
          @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = WhoDeletedAnOccurrence.class))
  static class ModelOnly {}

  private static final class Seam {
    static final AnnotationConfigApplicationContext CONTEXT =
        new AnnotationConfigApplicationContext(ModelOnly.class);
  }
}
