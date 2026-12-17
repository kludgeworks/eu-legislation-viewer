// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSections;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The sections that the comparison gives to the documentation of the API. */
@Configuration(proxyBeanMethods = false)
class ComparisonApiDocSections {
  /** The resources of the comparison, after those of the catalogue. */
  @Bean
  ApiDocSections comparisonApiSections() {
    return ComparisonApiDocSectionList.comparisonApiDocSections();
  }
}
