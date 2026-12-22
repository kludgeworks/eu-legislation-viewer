// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueRuleBook;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.test.context.ContextConfiguration;

/** The Spring context of the catalogue's rules: the rule book of the catalogue. */
@CucumberContextConfiguration
@ContextConfiguration(classes = CatalogueRuleBook.class)
class CatalogueCucumberContext {}
