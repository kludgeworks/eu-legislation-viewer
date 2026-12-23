// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra;

import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.application.IngestRuleBook;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.test.context.ContextConfiguration;

/** The Spring context of the ingest rules: the rule book of the ingest. */
@CucumberContextConfiguration
@ContextConfiguration(classes = IngestRuleBook.class)
class IngestCucumberContext {}
