// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.test.context.ContextConfiguration;

/**
 * The Spring context of the content rules. It is empty: the content module has no rule book yet.
 */
@CucumberContextConfiguration
@ContextConfiguration(classes = ContentCucumberContext.NoRuleBook.class)
class ContentCucumberContext {

  /** A configuration with no beans. */
  @TestConfiguration(proxyBeanMethods = false)
  static class NoRuleBook {}
}
