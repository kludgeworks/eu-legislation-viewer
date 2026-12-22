// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.rules;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an interface that is a rule point: the place in the code where more than one business rule
 * applies to the same fact. Each implementation is one rule, a named class whose one method has
 * {@link BusinessRule}. A list of the implementations, beside the interface, gives the order in
 * which the rules apply. The code that uses the point applies the rules of the list and decides
 * nothing about the law.
 *
 * <p>An implementation is never a lambda or a method reference. A named class keeps the mark on its
 * method, so the rules check sees each rule.
 *
 * <p>It is a jMolecules stereotype, {@code kludgeworks.RulePoint}, which {@code
 * META-INF/jmolecules-stereotypes.json} of this library declares.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface RulePoint {}
