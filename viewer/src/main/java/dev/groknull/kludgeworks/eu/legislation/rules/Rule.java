// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.rules;

import org.springframework.plugin.core.Plugin;

/**
 * A business rule: a condition on facts, and the answer that it gives when the condition is true. A
 * rule point is an interface that extends this one. Each rule of the point is a named class that
 * implements the point.
 *
 * <p>A rule reads only its facts. It does not ask a rule point and it does not call a different
 * rule: the code that asks the point gives it each fact.
 *
 * @param <F> the facts that the rules of the point read
 * @param <A> the answer that the rules of the point give
 */
public interface Rule<F, A> extends Plugin<F> {

  /**
   * Returns whether this rule applies to {@code facts}: the condition of the rule. A rule that does
   * not declare a condition applies to all facts.
   */
  @Override
  default boolean supports(F facts) {
    return true;
  }

  /** Returns the answer of this rule. The rule applies to {@code facts}. */
  A answer(F facts);
}
