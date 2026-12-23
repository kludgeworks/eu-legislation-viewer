// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueRuleBook;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application.ComparisonRuleBook;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.application.ContentRuleBook;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.test.context.ContextConfiguration;

/**
 * The Spring context of the comparison's rules: the rule books of the comparison, the catalogue and
 * the content.
 */
@CucumberContextConfiguration
@ContextConfiguration(
    classes = {ComparisonRuleBook.class, CatalogueRuleBook.class, ContentRuleBook.class})
class ComparisonCucumberContext {}
