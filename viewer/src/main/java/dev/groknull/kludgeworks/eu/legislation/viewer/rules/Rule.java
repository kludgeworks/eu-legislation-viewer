// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.rules;

import org.jmolecules.ddd.types.ValueObject;

/**
 * A business rule as a value: a record whose components are its facts. Its name is the name of its
 * type in kebab case, without a final "Rule". Its group is the feature that has a rule of that
 * name. Code outside a rule (a domain service or an adapter) makes the rule with {@code new} and
 * asks {@link #answer}.
 *
 * @param <A> the answer of the rule
 */
public interface Rule<A> extends ValueObject {

  /** Returns the answer of the rule for its facts. */
  A answer();
}
