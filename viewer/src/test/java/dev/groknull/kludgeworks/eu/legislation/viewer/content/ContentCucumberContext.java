// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.test.context.ContextConfiguration;

/** The Spring context of the content rules: the rule book of the content. */
@CucumberContextConfiguration
@ContextConfiguration(classes = ContentServices.Rules.class)
class ContentCucumberContext {}
