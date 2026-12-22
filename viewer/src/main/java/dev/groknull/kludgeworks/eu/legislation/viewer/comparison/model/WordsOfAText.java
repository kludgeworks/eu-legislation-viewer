// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.Read;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.WhatCountsAsADifference.ReadingRule;
import java.util.List;
import org.jmolecules.ddd.annotation.Service;

/** What the comparison reads in a block or a token: the rules of {@link ReadingRule}, in turn. */
@Service
final class WordsOfAText {
  private final List<ReadingRule> rules;

  /**
   * Keeps the reading rules in their order.
   *
   * @param rules the reading rules, which Spring sorts by their order
   */
  WordsOfAText(List<ReadingRule> rules) {
    this.rules = List.copyOf(rules);
  }

  /**
   * Returns what {@code read} says after each reading rule, in their order. Each rule reads what
   * the rule before it gives. A rule that does not apply to that reading leaves it as it is.
   */
  String read(Read read) {
    var reading = read;
    for (var rule : rules) {
      if (rule.supports(reading)) {
        reading = reading.with(rule.answer(reading));
      }
    }
    return reading.text();
  }
}
