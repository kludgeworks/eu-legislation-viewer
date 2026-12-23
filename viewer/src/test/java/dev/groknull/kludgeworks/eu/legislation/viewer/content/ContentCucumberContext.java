// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueRuleBook;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.application.ContentRuleBook;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.test.context.ContextConfiguration;

/**
 * The Spring context of the content rules: the rule book of the content, and the rule book of the
 * catalogue, which tells the places of a text.
 */
@CucumberContextConfiguration
@ContextConfiguration(classes = {ContentRuleBook.class, CatalogueRuleBook.class})
class ContentCucumberContext {}
