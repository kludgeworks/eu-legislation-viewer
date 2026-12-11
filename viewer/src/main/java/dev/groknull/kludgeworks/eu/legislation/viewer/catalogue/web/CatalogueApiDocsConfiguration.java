// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSections;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Gives the catalogue's sections of the documentation of the API ({@link ApiDocs}): the list in
 * {@code CatalogueApiDocSections.kt}.
 */
@Configuration(proxyBeanMethods = false)
class CatalogueApiDocsConfiguration {
  /** The resources and the problem types of the catalogue, each kind in the order of the page. */
  @Bean
  ApiDocSections catalogueApiDocSections() {
    return new ApiDocSections(CatalogueApiDocSections.getApiDocSections());
  }
}
