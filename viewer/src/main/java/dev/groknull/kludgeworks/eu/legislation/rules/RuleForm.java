// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.rules;

/** How the rules of one rule point give the answer of the point. */
public enum RuleForm {
  /** The first rule that applies gives the answer, and the default rule applies to all facts. */
  FIRST,
  /** The first rule that applies gives the answer, or no rule applies and there is no answer. */
  FIRST_OR_NONE,
  /** Each rule that applies gives an answer. */
  EACH,
  /** Each rule reads the answer of the rule before it. */
  IN_TURN
}
