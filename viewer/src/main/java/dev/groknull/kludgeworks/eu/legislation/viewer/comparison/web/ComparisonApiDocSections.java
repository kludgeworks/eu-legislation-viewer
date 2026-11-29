// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiSection;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiSections;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The sections that the comparison gives to the documentation of the API. */
@Configuration(proxyBeanMethods = false)
class ComparisonApiDocSections {
  private static final String RESOURCES = "comparison/api/resources/";

  /** The resources of the comparison, after those of the catalogue. */
  @Bean
  ApiSections comparisonApiSections() {
    return ApiSections.of(
        ApiSection.resource(12, "comparison", "Comparison", RESOURCES + "comparison.jte"),
        ApiSection.resource(13, "difference", "Difference", RESOURCES + "difference.jte"));
  }
}
