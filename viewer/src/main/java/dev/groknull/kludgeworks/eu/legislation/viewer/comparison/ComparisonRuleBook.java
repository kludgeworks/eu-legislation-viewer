// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

/**
 * The rule book of the comparison: it makes a bean of each rule and of each domain service of the
 * module. A rule class has no Spring stereotype. This class is in the domain package until the seam
 * of the module is deleted; then it moves to {@code application}.
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(
    basePackageClasses = ComparisonRuleBook.class,
    useDefaultFilters = false,
    includeFilters = {
      @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = Rule.class),
      @Filter(type = FilterType.ANNOTATION, classes = Service.class)
    })
public class ComparisonRuleBook {}
