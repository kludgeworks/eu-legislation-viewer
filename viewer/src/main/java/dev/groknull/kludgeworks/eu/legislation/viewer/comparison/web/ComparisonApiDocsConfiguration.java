// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSections;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Gives the comparison's sections of the documentation of the API: the list in {@code
 * ComparisonApiDocSectionList.kt}. The catalogue collects them without knowing the comparison.
 */
@Configuration(proxyBeanMethods = false)
class ComparisonApiDocsConfiguration {
  /** The resources of the comparison, after those of the catalogue. */
  @Bean
  ApiDocSections comparisonApiDocSections() {
    return new ApiDocSections(ComparisonApiDocSectionList.getApiDocSections());
  }
}
