// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.ContextConfiguration;

/**
 * The Spring context of the content rules. It is empty: the content module has no rule book yet.
 */
@CucumberContextConfiguration
@ContextConfiguration(classes = ContentCucumberContext.NoRuleBook.class)
class ContentCucumberContext {

  /** A configuration with no beans. */
  @Configuration(proxyBeanMethods = false)
  static class NoRuleBook {}
}
