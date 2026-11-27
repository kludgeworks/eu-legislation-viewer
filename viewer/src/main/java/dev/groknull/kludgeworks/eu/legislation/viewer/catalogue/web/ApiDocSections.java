// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiSection;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiSections;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The sections that the catalogue gives to the documentation of the API ({@link ApiDocs}). */
@Configuration(proxyBeanMethods = false)
class ApiDocSections {
  private static final String RESOURCES = "catalogue/api/resources/";
  private static final String PROBLEMS = "catalogue/api/problems/";

  /** The resources and the problem types of the catalogue, each kind in the order of the page. */
  @Bean
  ApiSections catalogueApiSections() {
    return ApiSections.of(
        ApiSection.resource(1, "root", "Root", RESOURCES + "root.jte"),
        ApiSection.resource(2, "act", "Act", RESOURCES + "act.jte"),
        ApiSection.resource(3, "version", "Version", RESOURCES + "version.jte"),
        ApiSection.resource(4, "on", "The law on a day", RESOURCES + "on.jte"),
        ApiSection.resource(5, "history", "History", RESOURCES + "history.jte"),
        ApiSection.resource(6, "amendments", "Amendments", RESOURCES + "amendments.jte"),
        ApiSection.resource(7, "text", "Text", RESOURCES + "text.jte"),
        ApiSection.resource(8, "outline", "Outline", RESOURCES + "outline.jte"),
        ApiSection.resource(9, "occurrence", "Occurrence", RESOURCES + "occurrence.jte"),
        ApiSection.resource(10, "preparation", "Preparation", RESOURCES + "preparation.jte"),
        ApiSection.problem(1, "before-first-version", PROBLEMS + "beforeFirstVersion.jte"),
        ApiSection.problem(2, "text-failed", PROBLEMS + "textFailed.jte"));
  }
}
