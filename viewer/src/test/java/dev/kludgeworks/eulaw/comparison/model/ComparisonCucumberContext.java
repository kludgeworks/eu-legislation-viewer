// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.test.context.ContextConfiguration;

/**
 * The Spring context of the comparison's rules: the rule books of the comparison, the catalogue and
 * the content.
 */
@CucumberContextConfiguration
@ContextConfiguration(classes = ComparisonServices.Rules.class)
class ComparisonCucumberContext {}
