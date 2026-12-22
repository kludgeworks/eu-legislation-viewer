// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra;

import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.test.context.ContextConfiguration;

/** The Spring context of the ingest rules. It is empty: the ingest module has no rule book yet. */
@CucumberContextConfiguration
@ContextConfiguration(classes = IngestCucumberContext.NoRuleBook.class)
class IngestCucumberContext {

  /** A configuration with no beans. */
  @TestConfiguration(proxyBeanMethods = false)
  static class NoRuleBook {}
}
