// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.web;

import dev.kludgeworks.eulaw.site.ApiDocSections;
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
