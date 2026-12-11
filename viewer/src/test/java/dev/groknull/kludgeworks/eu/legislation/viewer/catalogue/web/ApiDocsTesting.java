// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ImportSelector;
import org.springframework.core.type.AnnotationMetadata;

/**
 * Gives a controller test, with {@code @WebMvcTest}, the documentation of the API as the app has
 * it: {@link ApiDocs} and the sections that each module gives. The test slice leaves out the
 * configurations that give them.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import({ApiDocs.class, ApiDocsTesting.Sections.class})
public class ApiDocsTesting {
  /**
   * The sections of each module. The comparison is another module, so its sections are named, not
   * referred to.
   */
  static final class Sections implements ImportSelector {
    @Override
    public String[] selectImports(AnnotationMetadata metadata) {
      return new String[] {
        CatalogueApiDocsConfiguration.class.getName(),
        "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ComparisonApiDocsConfiguration"
      };
    }
  }
}
