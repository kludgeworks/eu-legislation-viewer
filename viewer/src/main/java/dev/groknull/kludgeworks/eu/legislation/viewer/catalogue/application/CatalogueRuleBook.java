// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

/**
 * The rule book of the catalogue: it makes a bean of each rule and of each domain service of the
 * module. It scans the base package of the module. A rule class has no Spring stereotype.
 */
@Configuration(proxyBeanMethods = false)
// IntelliJ finds no package for basePackageClasses in a one-file source root. Name the package.
@ComponentScan(
    basePackages = "dev.groknull.kludgeworks.eu.legislation.viewer.catalogue",
    useDefaultFilters = false,
    includeFilters = {
      @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = Rule.class),
      @Filter(type = FilterType.ANNOTATION, classes = Service.class)
    })
public class CatalogueRuleBook {}
