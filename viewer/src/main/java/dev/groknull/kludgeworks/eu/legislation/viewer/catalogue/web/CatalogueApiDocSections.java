// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSections;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The sections that the catalogue gives to the documentation of the API ({@link ApiDocs}). */
@Configuration(proxyBeanMethods = false)
class CatalogueApiDocSections {
  /** The resources and the problem types of the catalogue, each kind in the order of the page. */
  @Bean
  ApiDocSections catalogueApiSections() {
    return CatalogueApiDocSectionList.catalogueApiDocSections();
  }
}
