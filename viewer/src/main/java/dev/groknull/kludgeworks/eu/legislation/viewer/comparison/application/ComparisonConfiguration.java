// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.stereotype.Service;

/**
 * Makes a bean of each domain service of the comparison, from a scan of the base package of the
 * module. Code outside a rule (a domain service or an adapter) makes a rule with {@code new} and
 * asks {@code answer()}.
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(
    // IntelliJ does not find a class of a folder that two Bazel targets share, so use a name.
    basePackages = "dev.groknull.kludgeworks.eu.legislation.viewer.comparison",
    useDefaultFilters = false,
    includeFilters = @Filter(type = FilterType.ANNOTATION, classes = Service.class),
    // The application services are also @Service, but they need infrastructure.
    excludeFilters = @Filter(type = FilterType.REGEX, pattern = ".*\\.application\\..*"))
public class ComparisonConfiguration {}
