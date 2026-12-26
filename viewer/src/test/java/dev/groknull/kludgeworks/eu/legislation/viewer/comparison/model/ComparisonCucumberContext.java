// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.test.context.ContextConfiguration;

/**
 * The Spring context of the comparison's rules: the rule books of the comparison, the catalogue and
 * the content.
 */
@CucumberContextConfiguration
@ContextConfiguration(classes = RuleBooks.OfTheComparison.class)
class ComparisonCucumberContext {}
