// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ImportSelector;
import org.springframework.core.type.AnnotationMetadata;

/**
 * Gives a controller test, with {@code @WebMvcTest}, the documentation of the API as the app has
 * it: {@link ApiDocs}, the sections that each module gives, and the precompiled templates that
 * write them. In the app, the jte starter gives the templates, but the test slice leaves it out.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import({ApiDocs.class, ApiDocsTesting.Sections.class})
public class ApiDocsTesting {
  @Bean
  TemplateEngine templateEngine() {
    return TemplateEngine.createPrecompiled(ContentType.Html);
  }

  /**
   * The sections of each module. The comparison is another module, so its sections are named, not
   * referred to.
   */
  static final class Sections implements ImportSelector {
    @Override
    public String[] selectImports(AnnotationMetadata metadata) {
      return new String[] {
        ApiDocSections.class.getName(),
        "dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ComparisonApiDocSections"
      };
    }
  }
}
