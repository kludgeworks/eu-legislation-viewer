// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonRuleBook;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.test.context.ContextConfiguration;

/** The Spring context of the comparison's rules: the rule book of the comparison. */
@CucumberContextConfiguration
@ContextConfiguration(classes = ComparisonRuleBook.class)
class ComparisonCucumberContext {}
