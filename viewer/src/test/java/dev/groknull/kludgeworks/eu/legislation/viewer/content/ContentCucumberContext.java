// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueRuleBook;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.test.context.ContextConfiguration;

/**
 * The Spring context of the content rules: the rule book of the catalogue, which tells the places
 * of a text. The content module has no rule book yet.
 */
@CucumberContextConfiguration
@ContextConfiguration(classes = CatalogueRuleBook.class)
class ContentCucumberContext {}
