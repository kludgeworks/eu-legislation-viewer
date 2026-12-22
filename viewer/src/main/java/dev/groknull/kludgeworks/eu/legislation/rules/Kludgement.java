// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.rules;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks the code that applies a business rule. The rule is a {@code Rule} of a Gherkin feature in
 * {@code viewer/src/test/rules}: the feature is its {@link #group}, and the rule starts with its
 * {@link #name}, for example {@code Rule: acts-changed-together · Acts that changed an occurrence
 * together}.
 *
 * <p>Put the mark on one of these:
 *
 * <ul>
 *   <li>A rule point: an interface that extends {@link Rule}. It has the group and the {@link
 *       #form}. If the point is one rule with cases, it has the name also, and its case classes
 *       have no mark.
 *   <li>A class of a point with more than one rule. It has the name of its rule.
 *   <li>A class that implements {@link Rule} directly: a rule that is alone. It has the group and
 *       the name.
 *   <li>A method that decides one rule. It has the group and the name.
 * </ul>
 *
 * <p>The group and the name of a class are those on the class, else on the nearest interface that
 * it implements. A rule reads only its facts. It does not ask a rule point and it does not call a
 * different rule.
 *
 * <p>It is a jMolecules stereotype, {@code kludgeworks.Kludgement}, which {@code
 * META-INF/jmolecules-stereotypes.json} of this library declares. jMolecules' tooling, for example
 * its support in the IDE, reads the file and shows the code that has the mark.
 *
 * <p>The rules check fails if a rule of a feature has no code that applies it, if this mark names a
 * rule that no feature has, or if a rule reaches a different rule or a rule point. The wiki shows
 * the code beside each rule.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface Kludgement {
  /** The feature that has the rule: none, or one. */
  RuleGroup[] group() default {};

  /** The name of the rule in its feature, in kebab case. For example, {@code tags-else-cellar}. */
  String name() default "";

  /** How the rules of a point give its answer. Only the mark on a point uses it. */
  RuleForm form() default RuleForm.FIRST;
}
