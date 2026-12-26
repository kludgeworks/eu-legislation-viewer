// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.stereotype.Service;

/**
 * Makes a bean of each domain service of the catalogue, from a scan of the base package of the
 * module. Code outside a rule (a domain service or an adapter) makes a rule with {@code new} and
 * asks {@code answer()}.
 */
@Configuration(proxyBeanMethods = false)
// IntelliJ finds no package for basePackageClasses in a one-file source root. Name the package.
@ComponentScan(
    basePackages = "dev.groknull.kludgeworks.eu.legislation.viewer.catalogue",
    useDefaultFilters = false,
    includeFilters = @Filter(type = FilterType.ANNOTATION, classes = Service.class),
    // The application services are also @Service, but they need infrastructure.
    excludeFilters = @Filter(type = FilterType.REGEX, pattern = ".*\\.application\\..*"))
public class CatalogueConfiguration {}
