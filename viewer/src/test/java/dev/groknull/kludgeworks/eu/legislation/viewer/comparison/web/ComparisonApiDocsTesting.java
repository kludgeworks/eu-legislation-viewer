// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

/** Gives the comparison's sections to a controller test of the documentation of the API. */
@TestConfiguration(proxyBeanMethods = false)
@Import(ComparisonApiDocSections.class)
public class ComparisonApiDocsTesting {}
