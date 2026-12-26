// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra;

import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.test.context.ContextConfiguration;

/**
 * The Spring context of the ingest rules. The steps make what they need, so the context has only
 * this class.
 */
@CucumberContextConfiguration
@ContextConfiguration(classes = IngestCucumberContext.class)
class IngestCucumberContext {}
