// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.application;

import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Ingest;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

/**
 * The rule book of the ingest: it makes a bean of each rule and of each domain service of the
 * module. It scans the base package of the module. A rule class has no Spring stereotype.
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(
    basePackageClasses = Ingest.class,
    useDefaultFilters = false,
    includeFilters = {
      @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = Rule.class),
      @Filter(type = FilterType.ANNOTATION, classes = Service.class)
    })
public class IngestRuleBook {}
